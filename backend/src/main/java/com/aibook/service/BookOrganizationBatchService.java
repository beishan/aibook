package com.aibook.service;

import com.aibook.model.entity.Book;
import com.aibook.model.entity.BookOrganizationItem;
import com.aibook.model.entity.BookOrganizationItem.Status;
import com.aibook.model.entity.BookOrganizationJob;
import com.aibook.model.entity.User;
import com.aibook.repository.BookOrganizationItemRepository;
import com.aibook.repository.BookOrganizationJobRepository;
import com.aibook.repository.BookRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Slf4j
public class BookOrganizationBatchService {
    private static final int MAX_BATCH_SIZE = 30;
    private static final List<Status> UNFINISHED = List.of(Status.PENDING, Status.RUNNING);
    private static final TypeReference<List<BookMetadataAiService.Suggestion>> SUGGESTIONS = new TypeReference<>() {};
    private static final TypeReference<List<AuditEntry>> AUDIT = new TypeReference<>() {};

    private final BookOrganizationJobRepository jobs;
    private final BookOrganizationItemRepository items;
    private final BookRepository books;
    private final BookService bookService;
    private final BookMetadataAiService ai;
    private final ObjectMapper mapper;
    private final TransactionTemplate transactions;
    private final AtomicBoolean running = new AtomicBoolean();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    public record JobSummary(Long id, String model, Instant createdAt) {}

    public record ItemView(Long id, Long bookId, String title, Status status, String failure,
                           String suggestionRevision, List<BookMetadataAiService.Suggestion> suggestions,
                           List<AuditEntry> audit) {}

    public record AuditEntry(BookService.MetadataChange change, Instant appliedAt, Instant undoneAt) {}

    public record UndoOutcome(Long itemId, List<String> restored, List<String> conflicts, String error) {}

    public record ApplySelection(Long itemId, String suggestionRevision, List<String> fields) {}

    public enum ApplyStatus { APPLIED, ALREADY_APPLIED, CONFLICT, FAILED }

    public record ApplyOutcome(Long itemId, ApplyStatus status, String message) {}

    public record JobView(JobSummary job, List<ItemView> items) {}

    private record Lease(Long itemId, Long bookId, User user, String model, String token) {}

    @Transactional
    public JobView create(List<Long> requested, String model, User user) {
        if (requested == null || requested.isEmpty() || requested.size() > MAX_BATCH_SIZE
                || requested.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "每批请选择 1 至 30 本书");
        }
        if (!ai.hasEndpoint() || model == null || model.isBlank() || model.length() > 255) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "尚未配置元信息整理模型");
        }
        lockQueueOwner(user);
        var ids = new LinkedHashSet<>(requested);
        if (items.countByJobUserIdAndStatusIn(user.getId(), UNFINISHED) + ids.size() > MAX_BATCH_SIZE) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "当前排队和运行中的书目不能超过 30 本");
        }

        Map<Long, Book> owned = new HashMap<>();
        books.findByIdInAndUser(List.copyOf(ids), user).stream()
                .filter(book -> book.getDeletedAt() == null)
                .forEach(book -> owned.put(book.getId(), book));
        if (owned.size() != ids.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "部分书籍不存在或无权访问");
        }

        var job = new BookOrganizationJob();
        job.setUser(user);
        job.setModel(model);
        jobs.save(job);
        Instant now = Instant.now();
        var queued = ids.stream().map(id -> {
            var item = new BookOrganizationItem();
            item.setJob(job);
            item.setBook(owned.get(id));
            item.setReadyAt(now);
            return item;
        }).toList();
        return new JobView(summary(job), items.saveAll(queued).stream().map(this::view).toList());
    }

    @Transactional(readOnly = true)
    public List<JobSummary> list(User user) {
        return jobs.findTop20ByUserIdOrderByIdDesc(user.getId()).stream().map(this::summary).toList();
    }

    @Transactional(readOnly = true)
    public JobView get(Long jobId, User user) {
        var job = ownedJob(jobId, user);
        return new JobView(summary(job), items.findByJobIdOrderByIdAsc(jobId).stream().map(this::view).toList());
    }

    @Transactional
    public ItemView apply(Long jobId, Long itemId, String revision, List<String> fields, User user) {
        var item = ownedItem(jobId, itemId, user);
        applySelection(item, revision, fields, user);
        return view(item);
    }

    public List<ApplyOutcome> applyMany(Long jobId, List<ApplySelection> selections, User user) {
        if (selections == null || selections.isEmpty() || selections.size() > MAX_BATCH_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择 1 至 30 本待应用的书籍");
        }
        var itemIds = new HashSet<Long>();
        for (ApplySelection selection : selections) {
            if (selection == null || selection.itemId() == null || selection.itemId() <= 0
                    || !itemIds.add(selection.itemId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "包含重复或无效的书目");
            }
            validateFields(selection.fields());
        }
        ownedJob(jobId, user);
        var outcomes = new ArrayList<ApplyOutcome>();
        for (ApplySelection selection : selections) {
            try {
                var status = transactions.execute(transaction -> applySelection(
                        ownedItem(jobId, selection.itemId(), user), selection.suggestionRevision(),
                        selection.fields(), user));
                outcomes.add(new ApplyOutcome(selection.itemId(), status, null));
            } catch (ResponseStatusException ex) {
                ApplyStatus status = ex.getStatusCode().value() == HttpStatus.CONFLICT.value()
                        ? ApplyStatus.CONFLICT : ApplyStatus.FAILED;
                outcomes.add(new ApplyOutcome(selection.itemId(), status, ex.getReason()));
            } catch (RuntimeException ex) {
                log.warn("Unable to apply book organization item {}: {}",
                        selection.itemId(), ex.getClass().getSimpleName());
                outcomes.add(new ApplyOutcome(selection.itemId(), ApplyStatus.FAILED, "应用失败，请稍后重试"));
            }
        }
        return List.copyOf(outcomes);
    }

    private ApplyStatus applySelection(BookOrganizationItem item, String revision, List<String> fields, User user) {
        if (item.getStatus() == Status.APPLIED) {
            return ApplyStatus.ALREADY_APPLIED;
        }
        if (item.getStatus() != Status.READY) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该书目没有待应用的建议");
        }
        validateFields(fields);
        if (revision == null || !revision.equals(suggestionRevision(item))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "建议已更新，请刷新后重新审核");
        }
        var selected = new LinkedHashSet<>(fields);
        var edits = readSuggestions(item).stream()
                .filter(suggestion -> selected.contains(suggestion.field()))
                .map(suggestion -> new BookService.MetadataEdit(
                        suggestion.field(), suggestion.original(), suggestion.proposed()))
                .toList();
        if (edits.isEmpty() || edits.size() != selected.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "包含无效的建议字段");
        }
        var application = bookService.applyMetadataOrganizationWithAudit(item.getBook().getId(), edits, user);
        Instant now = Instant.now();
        saveAudit(item, application.changes().stream().map(change -> new AuditEntry(change, now, null)).toList());
        item.setStatus(Status.APPLIED);
        return ApplyStatus.APPLIED;
    }

    @Transactional
    public UndoOutcome undo(Long jobId, Long itemId, User user) {
        return undoItem(ownedItem(jobId, itemId, user), user);
    }

    public List<UndoOutcome> undoBatch(Long jobId, List<Long> itemIds, User user) {
        if (itemIds == null || itemIds.isEmpty() || itemIds.size() > MAX_BATCH_SIZE
                || itemIds.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择要撤销的书目");
        }
        ownedJob(jobId, user);
        var results = new ArrayList<UndoOutcome>();
        for (Long itemId : new LinkedHashSet<>(itemIds)) {
            try {
                results.add(transactions.execute(transaction -> undoItem(ownedItem(jobId, itemId, user), user)));
            } catch (ResponseStatusException ex) {
                results.add(new UndoOutcome(itemId, List.of(), List.of(), ex.getReason()));
            } catch (RuntimeException ex) {
                log.warn("Unable to undo book organization item {}: {}", itemId, ex.getClass().getSimpleName());
                results.add(new UndoOutcome(itemId, List.of(), List.of(), "撤销失败，请稍后重试"));
            }
        }
        return List.copyOf(results);
    }

    private UndoOutcome undoItem(BookOrganizationItem item, User user) {
        if (item.getStatus() != Status.APPLIED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该书目没有已应用的变更");
        }
        var audit = readAudit(item);
        var changes = audit.stream().filter(entry -> entry.undoneAt() == null).map(AuditEntry::change).toList();
        if (changes.isEmpty()) {
            return new UndoOutcome(item.getId(), List.of(), List.of(), null);
        }
        var result = bookService.undoMetadataOrganization(item.getBook().getId(), changes, user);
        if (!result.restored().isEmpty()) {
            Instant now = Instant.now();
            saveAudit(item, audit.stream().map(entry -> entry.undoneAt() == null
                    && result.restored().contains(entry.change().field())
                    ? new AuditEntry(entry.change(), entry.appliedAt(), now) : entry).toList());
        }
        return new UndoOutcome(item.getId(), result.restored(), result.conflicts(), null);
    }

    private static void validateFields(List<String> fields) {
        if (fields == null || fields.isEmpty() || fields.size() > 5
                || fields.stream().anyMatch(Objects::isNull)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择要采纳的字段");
        }
    }

    @Transactional
    public JobView retryFailed(Long jobId, User user) {
        lockQueueOwner(user);
        var job = ownedJob(jobId, user);
        var entries = items.lockByJobAndStatus(jobId, Status.FAILED).stream()
                .filter(item -> item.getBook().getDeletedAt() == null).toList();
        if (items.countByJobUserIdAndStatusIn(user.getId(), UNFINISHED) + entries.size() > MAX_BATCH_SIZE) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "当前排队和运行中的书目不能超过 30 本");
        }
        var now = Instant.now();
        entries.forEach(item -> reset(item, now));
        return new JobView(summary(job), items.findByJobIdOrderByIdAsc(jobId).stream().map(this::view).toList());
    }

    @Transactional
    public ItemView regenerate(Long jobId, Long itemId, User user) {
        lockQueueOwner(user);
        var item = ownedItem(jobId, itemId, user);
        if (item.getStatus() != Status.READY || item.getBook().getDeletedAt() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "当前书目无法重新生成建议");
        }
        if (items.countByJobUserIdAndStatusIn(user.getId(), UNFINISHED) >= MAX_BATCH_SIZE) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "当前排队和运行中的书目不能超过 30 本");
        }
        reset(item, Instant.now());
        return view(item);
    }

    private void reset(BookOrganizationItem item, Instant readyAt) {
        item.setStatus(Status.PENDING);
        item.setReadyAt(readyAt);
        item.setLeaseToken(null);
        item.setSuggestions(null);
        item.setFailure(null);
    }

    @Scheduled(fixedDelay = 2500, initialDelay = 5000)
    void dispatch() {
        if (running.compareAndSet(false, true)) {
            worker.execute(this::processOne);
        }
    }

    private void processOne() {
        try {
            Lease lease = transactions.execute(status -> claim());
            if (lease != null) {
                generate(lease);
            }
        } catch (RuntimeException ex) {
            log.warn("Unable to process book organization job: {}", ex.getClass().getSimpleName());
        } finally {
            running.set(false);
        }
    }

    private Lease claim() {
        var now = Instant.now();
        return items.claimable(now).map(item -> {
            var token = UUID.randomUUID().toString();
            item.setStatus(Status.RUNNING);
            item.setReadyAt(now.plusSeconds(120));
            item.setLeaseToken(token);
            return new Lease(item.getId(), item.getBook().getId(), item.getJob().getUser(),
                    item.getJob().getModel(), token);
        }).orElse(null);
    }

    private void generate(Lease lease) {
        try {
            var suggestions = ai.previewWithModel(lease.bookId(), lease.user(), lease.model());
            finish(lease, suggestions.isEmpty() ? Status.EMPTY : Status.READY,
                    mapper.writeValueAsString(suggestions), null);
        } catch (ResponseStatusException ex) {
            if (ex.getStatusCode().value() == 429) {
                finish(lease, Status.PENDING, null, null);
            } else {
                finish(lease, Status.FAILED, null, ex.getReason());
            }
        } catch (JsonProcessingException | RuntimeException ex) {
            finish(lease, Status.FAILED, null, "生成建议失败，请稍后重试");
        }
    }

    private void finish(Lease lease, Status status, String suggestions, String message) {
        transactions.executeWithoutResult(transaction -> items.lockById(lease.itemId()).ifPresent(item -> {
            if (item.getStatus() != Status.RUNNING || !Objects.equals(item.getLeaseToken(), lease.token())) {
                return;
            }
            if (status == Status.PENDING) {
                reset(item, Instant.now().plusSeconds(10));
                return;
            }
            item.setStatus(status);
            item.setReadyAt(null);
            item.setLeaseToken(null);
            item.setSuggestions(suggestions);
            item.setFailure(message);
        }));
    }

    private void lockQueueOwner(User user) {
        jobs.lockQueueOwner(user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "账户不存在"));
    }

    private BookOrganizationJob ownedJob(Long id, User user) {
        return jobs.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "整理任务不存在"));
    }

    private BookOrganizationItem ownedItem(Long jobId, Long itemId, User user) {
        return items.lockOwned(itemId, jobId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "整理书目不存在"));
    }

    private JobSummary summary(BookOrganizationJob job) {
        return new JobSummary(job.getId(), job.getModel(), job.getCreatedAt());
    }

    private ItemView view(BookOrganizationItem item) {
        var book = item.getBook();
        boolean ready = item.getStatus() == Status.READY;
        return new ItemView(item.getId(), book.getId(), book.getTitle(), item.getStatus(), item.getFailure(),
                ready ? suggestionRevision(item) : null, ready ? readSuggestions(item) : List.of(),
                item.getStatus() == Status.APPLIED ? readAudit(item) : List.of());
    }

    private List<AuditEntry> readAudit(BookOrganizationItem item) {
        if (item.getApplicationAudit() == null) {
            return List.of();
        }
        try {
            return mapper.readValue(item.getApplicationAudit(), AUDIT);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Cannot read book organization audit", ex);
        }
    }

    private void saveAudit(BookOrganizationItem item, List<AuditEntry> audit) {
        try {
            item.setApplicationAudit(mapper.writeValueAsString(audit));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Cannot store book organization audit", ex);
        }
    }

    private static String suggestionRevision(BookOrganizationItem item) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(item.getSuggestions().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private List<BookMetadataAiService.Suggestion> readSuggestions(BookOrganizationItem item) {
        try {
            return mapper.readValue(item.getSuggestions(), SUGGESTIONS);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Cannot read book organization suggestions", ex);
        }
    }

    @PreDestroy
    void close() {
        worker.shutdownNow();
    }
}
