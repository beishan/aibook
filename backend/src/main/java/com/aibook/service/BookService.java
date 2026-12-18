package com.aibook.service;

import com.aibook.dto.BookDTO;
import com.aibook.dto.TagDTO;
import com.aibook.model.entity.Book;
import com.aibook.model.entity.BookScanSource;
import com.aibook.model.entity.LibraryMembershipView;
import com.aibook.model.entity.Category;
import com.aibook.model.entity.OperationLog;
import com.aibook.model.entity.Tag;
import com.aibook.model.entity.User;
import com.aibook.util.BookMetadataSources;
import com.aibook.repository.BookHighlightRepository;
import com.aibook.repository.BookListRepository;
import com.aibook.repository.BookRepository;
import com.aibook.repository.BookmarkRepository;
import com.aibook.repository.ReadingProgressRepository;
import com.aibook.repository.RewriteProjectRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 书籍服务
 */
@Service
@RequiredArgsConstructor
public class BookService {
    @org.springframework.beans.factory.annotation.Autowired
    private com.aibook.library.LibraryLifecycle libraryLifecycle;


    @PersistenceContext
    private EntityManager entityManager;

    private final BookRepository bookRepository;
    private final ReadingProgressRepository readingProgressRepository;
    private final BookmarkRepository bookmarkRepository;
    private final BookHighlightRepository bookHighlightRepository;
    private final BookListRepository bookListRepository;
    @Autowired(required = false)
    private RewriteProjectRepository rewriteProjectRepository;
    private final CategoryService categoryService;
    private final TagService tagService;
    private final AuthorService authorService;
    private final OperationLogService operationLogService;

    @Transactional(readOnly = true)
    public List<String> sourceSites(User user) {
        return bookRepository.findSourceSites(user, Book.SourceType.CRAWLER);
    }

    public record SourceDetails(List<String> sites, List<Long> directories) {}

    @Transactional(readOnly = true)
    public Page<BookDTO> filterBooks(User user, String keyword, String format, String status,
            Long categoryId, boolean includeChildren, Long tagId, String sourceType,
            String sourceSiteName, Pageable pageable) {
        return filterBooks(user, keyword, format, status, categoryId, includeChildren, tagId,
                sourceType, sourceSiteName, pageable, null, null);
    }

    public Page<BookDTO> filterBooks(User user, String keyword, String format, String status,
            Long categoryId, boolean includeChildren, Long tagId, String sourceType,
            String sourceSiteName, Pageable pageable, java.time.LocalDate addedFrom,
            java.time.LocalDate addedTo) {
        return filterBooks(user, keyword, format, status, categoryId, includeChildren, tagId,
                sourceType, new SourceDetails(
                        sourceSiteName == null || sourceSiteName.isBlank() ? List.of() : List.of(sourceSiteName),
                        List.of()), pageable, addedFrom, addedTo, null);
    }

    @Transactional(readOnly = true)
    public Page<BookDTO> filterBooks(User user, String keyword, String format, String status,
            Long categoryId, boolean includeChildren, Long tagId, String sourceType,
            SourceDetails details, Pageable pageable, java.time.LocalDate addedFrom,
            java.time.LocalDate addedTo, Long excludeLibraryId) {
        var specification = libraryBookSpecification(user, keyword, format, status, categoryId,
                includeChildren, tagId, sourceType, details, addedFrom, addedTo, excludeLibraryId);
        return bookRepository.findAll(specification, pageable).map(this::convertToDTO);
    }

    public Specification<Book> libraryBookSpecification(User user, String keyword, String format, String status,
            Long categoryId, boolean includeChildren, Long tagId, String sourceType,
            SourceDetails details, java.time.LocalDate addedFrom, java.time.LocalDate addedTo,
            Long excludeLibraryId) {
        if (excludeLibraryId != null && bookRepository.countOwnedLibrary(excludeLibraryId, user.getId()) != 1) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "图书馆不存在或无权访问");
        }
        if (addedFrom != null && addedTo != null && addedFrom.isAfter(addedTo)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "入库时间范围无效");
        }
        Book.SourceType source = parseFilterEnum(sourceType, Book.SourceType.class, "书籍来源");
        Book.ReadingStatus readingStatus = parseFilterEnum(status, Book.ReadingStatus.class, "阅读状态");
        if (!details.sites().isEmpty() && source != Book.SourceType.CRAWLER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "网站来源必须选择爬取类型");
        }
        if (!details.directories().isEmpty() && source != Book.SourceType.DIRECTORY_SCAN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "扫描配置必须选择目录扫描类型");
        }
        List<Long> categoryIds = null;
        if (categoryId != null) {
            categoryService.getOwnedCategory(categoryId, user);
            categoryIds = includeChildren
                    ? categoryService.getCategoryAndDescendantIds(categoryId, user)
                    : List.of(categoryId);
        }
        List<Long> ownedCategoryIds = categoryIds;
        return (root, query, cb) -> {
            var predicates = new ArrayList<Predicate>();
            predicates.add(cb.equal(root.get("user"), user));
            predicates.add(cb.isNull(root.get("deletedAt")));
            predicates.add(cb.isNotNull(root.get("format")));
            var scanSources = query.subquery(Long.class);
            var scanSource = scanSources.from(BookScanSource.class);
            scanSources.select(cb.literal(1L)).where(cb.equal(scanSource.get("book"), root));
            var visibleSources = query.subquery(Long.class);
            var visibleSource = visibleSources.from(BookScanSource.class);
            var directory = visibleSource.get("scanDirectory");
            var visible = cb.or(cb.isTrue(directory.get("libraryVisible")),
                    cb.isNull(directory.get("libraryVisible")));
            var sameBook = cb.equal(visibleSource.get("book"), root);
            visibleSources.select(cb.literal(1L));
            if (details.directories().isEmpty()) {
                visibleSources.where(sameBook, visible);
                predicates.add(cb.or(cb.not(cb.exists(scanSources)), cb.exists(visibleSources)));
            } else {
                visibleSources.where(sameBook, visible, cb.equal(directory.get("user"), user),
                        directory.get("id").in(details.directories()));
                predicates.add(cb.exists(visibleSources));
            }
            if (excludeLibraryId != null) {
                var membership = query.subquery(Long.class);
                var member = membership.from(LibraryMembershipView.class);
                membership.select(cb.literal(1L)).where(
                        cb.equal(member.get("libraryId"), excludeLibraryId),
                        cb.equal(member.get("bookId"), root.get("id")));
                predicates.add(cb.not(cb.exists(membership)));
            }
            if (addedFrom != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), addedFrom.atStartOfDay()));
            }
            if (addedTo != null) {
                predicates.add(cb.lessThan(root.get("createdAt"), addedTo.plusDays(1).atStartOfDay()));
            }
            if (format != null && !format.isBlank()) {
                predicates.add(cb.equal(root.get("format"), format));
            }
            if (readingStatus != null) {
                predicates.add(cb.equal(root.get("readingStatus"), readingStatus));
            }
            if (ownedCategoryIds != null) {
                predicates.add(root.get("category").get("id").in(ownedCategoryIds));
            }
            if (tagId != null) {
                query.distinct(true);
                predicates.add(cb.equal(root.join("tags").get("id"), tagId));
            }
            if (source != null) predicates.add(cb.equal(root.get("sourceType"), source));
            if (!details.sites().isEmpty()) {
                predicates.add(root.get("sourceSiteName").in(details.sites()));
            }
            if (keyword != null && !keyword.isBlank()) {
                String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), pattern),
                        cb.like(cb.lower(root.get("author")), pattern),
                        cb.like(cb.lower(root.get("isbn")), pattern),
                        cb.like(cb.lower(root.get("description")), pattern)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    @Transactional(readOnly = true)
    public List<Long> findLibraryBookIds(Specification<Book> specification, int limit, Sort sort) {
        if (sort.isSorted()) {
            return bookRepository.findAll(specification, PageRequest.of(0, limit, sort))
                    .getContent().stream().map(Book::getId).toList();
        }
        var builder = entityManager.getCriteriaBuilder();
        var query = builder.createQuery(Long.class);
        var root = query.from(Book.class);
        query.select(root.get("id")).where(specification.toPredicate(root, query, builder));
        return entityManager.createQuery(query).setMaxResults(limit).getResultList();
    }

    @Transactional(readOnly = true)
    public List<BookDTO> findLibraryBooksByIds(Specification<Book> specification, List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return bookRepository.findAll(specification.and((root, query, cb) -> root.get("id").in(ids)))
                .stream().map(this::convertToDTO).toList();
    }

    private <E extends Enum<E>> E parseFilterEnum(String value, Class<E> type, String label) {
        if (value == null || value.isBlank()) return null;
        try {
            return Enum.valueOf(type, value.trim());
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + "无效");
        }
    }

    /**
     * 获取用户书籍列表
     */
    public Page<BookDTO> getBooks(User user, Pageable pageable) {
        Page<Book> books = bookRepository.findByUserAndDeletedAtIsNull(user, pageable);
        return books.map(this::convertToDTO);
    }

    /**
     * 根据格式筛选书籍
     */
    public Page<BookDTO> getBooksByFormat(User user, String format, Pageable pageable) {
        Page<Book> books = bookRepository.findByUserAndFormatAndDeletedAtIsNull(
                user, format, pageable);
        return books.map(this::convertToDTO);
    }

    /**
     * 根据阅读状态筛选书籍
     */
    public Page<BookDTO> getBooksByStatus(User user, Book.ReadingStatus status, Pageable pageable) {
        Page<Book> books = bookRepository.findByUserAndReadingStatusAndDeletedAtIsNull(
                user, status, pageable);
        return books.map(this::convertToDTO);
    }

    /**
     * 获取收藏书籍
     */
    public Page<BookDTO> getFavoriteBooks(User user, Pageable pageable) {
        Page<Book> books = bookRepository.findByUserAndIsFavoriteAndDeletedAtIsNull(
                user, true, pageable);
        return books.map(this::convertToDTO);
    }

    /**
     * 获取想读书籍
     */
    public Page<BookDTO> getWantedBooks(User user, Pageable pageable) {
        Page<Book> books = bookRepository.findByUserAndIsWantedAndDeletedAtIsNull(
                user, true, pageable);
        return books.map(this::convertToDTO);
    }

    /**
     * 根据分类筛选书籍
     */
    public Page<BookDTO> getBooksByCategory(
            User user, Long categoryId, boolean includeChildren, Pageable pageable) {
        categoryService.getOwnedCategory(categoryId, user);
        Page<Book> books = includeChildren
                ? bookRepository.findByUserAndCategoryIdInAndDeletedAtIsNull(
                        user, categoryService.getCategoryAndDescendantIds(categoryId, user), pageable)
                : bookRepository.findByUserAndCategoryIdAndDeletedAtIsNull(
                        user, categoryId, pageable);
        return books.map(this::convertToDTO);
    }

    /**
     * 根据标签筛选书籍
     */
    public Page<BookDTO> getBooksByTag(User user, Long tagId, Pageable pageable) {
        Page<Book> books = bookRepository.findByUserAndTagId(user, tagId, pageable);
        return books.map(this::convertToDTO);
    }

    /**
     * 搜索书籍
     */
    public Page<BookDTO> searchBooks(User user, String keyword, Pageable pageable) {
        Page<Book> books = bookRepository.searchByKeyword(user, keyword, pageable);
        return books.map(this::convertToDTO);
    }

    /**
     * 获取书籍详情
     */
    public BookDTO getBookById(Long id, User user) {
        Book book = bookRepository.findByIdAndUserAndDeletedAtIsNull(id, user)
                .orElseThrow(() -> new RuntimeException("书籍不存在"));
        return convertToDTO(book);
    }

    /**
     * 获取书籍实体（用于刮削等操作）
     */
    public Book getBookEntity(Long id, User user) {
        return bookRepository.findByIdAndUserAndDeletedAtIsNull(id, user)
                .orElseThrow(() -> new RuntimeException("书籍不存在"));
    }

    /**
     * 获取用户所有书籍
     */
    public List<BookDTO> getAllBooks(User user) {
        List<Book> books = bookRepository.findByUserAndDeletedAtIsNull(user);
        return books.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * 更新书籍收藏状态
     */
    @Transactional
    public BookDTO toggleFavorite(Long id, User user) {
        Book book = getBookEntity(id, user);

        book.setIsFavorite(!Boolean.TRUE.equals(book.getIsFavorite()));
        bookRepository.save(book);
        return convertToDTO(book);
    }

    /**
     * 更新想读状态
     */
    @Transactional
    public BookDTO toggleWanted(Long id, User user) {
        Book book = getBookEntity(id, user);

        book.setIsWanted(!Boolean.TRUE.equals(book.getIsWanted()));
        bookRepository.save(book);
        return convertToDTO(book);
    }

    /**
     * 将书籍移入回收站。只更新数据库状态，绝不删除原始文件。
     */
    @Transactional
    public void deleteBook(Long id, User user) {
        Book book = getBookEntity(id, user);
        book.setDeletedAt(LocalDateTime.now());
        bookRepository.save(book);
        operationLogService.record(
                user, OperationLog.Action.DELETE_BOOK, book,
                "删除书籍《" + book.getTitle() + "》", "已移入回收站");
    }

    @Transactional
    public void moveBooksToTrash(List<Long> bookIds, User user) {
        List<Long> distinctIds = validateBookIds(bookIds);
        List<Book> books = bookRepository.findByIdInAndUser(distinctIds, user);
        if (books.size() != distinctIds.size()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "部分书籍不存在、已在回收站或无权访问");
        }
        LocalDateTime deletedAt = LocalDateTime.now();
        books.forEach(book -> book.setDeletedAt(deletedAt));
        bookRepository.saveAll(books);
        books.forEach(book -> operationLogService.record(
                user, OperationLog.Action.DELETE_BOOK, book,
                "删除书籍《" + book.getTitle() + "》", "批量操作，已移入回收站"));
    }

    @Transactional(readOnly = true)
    public Page<BookDTO> getTrash(
            User user, String keyword, Pageable pageable) {
        return bookRepository.findTrash(
                        user, keyword == null ? "" : keyword.trim(), pageable)
                .map(this::convertToDTO);
    }

    @Transactional(readOnly = true)
    public long getTrashCount(User user) {
        return bookRepository.countByUserAndDeletedAtIsNotNullAndPurgedAtIsNull(user);
    }

    @Transactional
    public List<BookDTO> restoreBooks(List<Long> bookIds, User user) {
        List<Book> books = getOwnedTrashBooks(bookIds, user);
        books.forEach(book -> book.setDeletedAt(null));
        List<Book> restoredBooks = bookRepository.saveAll(books);
        restoredBooks.forEach(book -> operationLogService.record(
                user, OperationLog.Action.RESTORE_BOOK, book,
                "恢复书籍《" + book.getTitle() + "》", "已从回收站恢复"));
        return restoredBooks.stream()
                .map(this::convertToDTO)
                .toList();
    }

    /**
     * 从回收站永久移除。清理业务关联并保留防重复导入墓碑，
     * 绝不删除 filePath 指向的原始文件。
     */
    @Transactional
    public void permanentlyDeleteBooks(List<Long> bookIds, User user) {
        List<Book> books = getOwnedTrashBooks(bookIds, user);
        books.forEach(book -> {
            operationLogService.record(
                    user, OperationLog.Action.PERMANENTLY_DELETE_BOOK, book,
                    "永久删除书籍《" + book.getTitle() + "》", "原始文件保留");
            purgeDatabaseRecordOnly(book);
        });
    }

    /**
     * 清空当前用户回收站。清理业务关联并保留防重复导入墓碑，
     * 不删除原始文件。
     */
    @Transactional
    public void emptyTrash(User user) {
        bookRepository.findByUserAndDeletedAtIsNotNullAndPurgedAtIsNull(user)
                .forEach(book -> {
                    operationLogService.record(
                            user, OperationLog.Action.PERMANENTLY_DELETE_BOOK, book,
                            "永久删除书籍《" + book.getTitle() + "》", "清空回收站，原始文件保留");
                    purgeDatabaseRecordOnly(book);
                });
    }

    /** 自动清理超过保留期限的回收站记录，原始文件始终保留。 */
    @Transactional
    public int purgeExpiredTrash(User user, LocalDateTime deletedBefore) {
        List<Book> books = bookRepository
                .findByUserAndDeletedAtBeforeAndPurgedAtIsNull(user, deletedBefore);
        books.forEach(book -> {
            operationLogService.record(
                    user, OperationLog.Action.PERMANENTLY_DELETE_BOOK, book,
                    "永久删除书籍《" + book.getTitle() + "》", "回收站到期自动清理，原始文件保留");
            purgeDatabaseRecordOnly(book);
        });
        return books.size();
    }

    private List<Book> getOwnedTrashBooks(List<Long> bookIds, User user) {
        List<Long> distinctIds = validateBookIds(bookIds);
        List<Book> books = bookRepository.findTrashByIds(distinctIds, user);
        if (books.size() != distinctIds.size()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "部分书籍不在回收站或无权访问");
        }
        return books;
    }

    private List<Long> validateBookIds(List<Long> bookIds) {
        if (bookIds == null || bookIds.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "书籍ID列表不能为空");
        }
        return bookIds.stream().distinct().toList();
    }

    private void purgeDatabaseRecordOnly(Book book) {
        if (rewriteProjectRepository != null && rewriteProjectRepository.existsByBook(book)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "书籍关联重写项目，请先恢复书籍并删除相关重写项目");
        }
        if (libraryLifecycle != null) libraryLifecycle.purge(book.getId());
        readingProgressRepository.deleteByBook(book);
        bookmarkRepository.deleteByBook(book);
        bookHighlightRepository.deleteByBook(book);
        bookListRepository.deleteBookAssociations(book.getId());
        book.setTags(new java.util.LinkedHashSet<>());
        book.setCategory(null);
        book.setIsFavorite(false);
        book.setIsWanted(false);
        book.setOnShelf(false);
        book.setShelfGroup(null);
        book.setShelfAddedAt(null);
        book.setShelfSortOrder(null);
        book.setNotes(null);
        book.setChapterInfo(null);
        book.setPurgedAt(LocalDateTime.now());
        bookRepository.save(book);
    }

    /**
     * 更新书籍元数据
     */
    @Transactional
    public BookDTO updateBookMetadata(Long id, BookDTO bookDTO, User user) {
        return applyBookMetadata(getBookEntity(id, user), bookDTO);
    }

    public record MetadataEdit(String field, String original, String proposed) {}

    public record MetadataState(String value, String label, String source) {}

    public record MetadataChange(String field, MetadataState before, MetadataState after) {}

    public record MetadataApplication(BookDTO book, List<MetadataChange> changes) {}

    public record MetadataUndo(List<String> restored, List<String> conflicts) {}

    @Transactional
    public BookDTO applyMetadataOrganization(Long id, List<MetadataEdit> edits, User user) {
        return applyMetadataOrganizationWithAudit(id, edits, user).book();
    }

    @Transactional
    public MetadataApplication applyMetadataOrganizationWithAudit(Long id, List<MetadataEdit> edits, User user) {
        if (edits == null || edits.isEmpty() || edits.size() > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择需要采纳的元信息");
        }
        Book book = lockOwnedMetadataBook(id, user);
        var before = new LinkedHashMap<String, MetadataState>();
        var patch = new BookDTO();
        Category proposedCategory = null;
        Set<Tag> proposedTags = Set.of();
        for (MetadataEdit edit : edits) {
            if (edit == null || edit.field() == null || before.containsKey(edit.field())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "包含无效的元信息建议");
            }
            MetadataState original = metadataState(book, edit.field());
            before.put(edit.field(), original);
            if (!Objects.equals(original.value(), edit.original())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "书籍元信息已变更，请重新生成建议");
            }
            switch (edit.field()) {
                case "category" -> proposedCategory = categoryService.getOwnedCategory(
                        parseMetadataIds(edit.proposed(), 1).getFirst(), user);
                case "tags" -> proposedTags = tagService.getOwnedTags(parseMetadataIds(edit.proposed(), 8), user);
                default -> applyMetadataTextEdit(patch, edit);
            }
        }
        if (proposedCategory != null) {
            book.setCategory(proposedCategory);
            BookMetadataSources.mark(book, "category", "manual");
        }
        if (!proposedTags.isEmpty()) {
            var tags = new LinkedHashSet<>(book.getTags());
            tags.addAll(proposedTags);
            book.setTags(tags);
            BookMetadataSources.mark(book, "tags", "manual");
        }
        BookDTO updated = applyBookMetadata(book, patch);
        List<MetadataChange> changes = before.entrySet().stream()
                .map(entry -> new MetadataChange(entry.getKey(), entry.getValue(), metadataState(book, entry.getKey())))
                .filter(change -> !change.before().equals(change.after()))
                .toList();
        return new MetadataApplication(updated, changes);
    }

    @Transactional
    public MetadataUndo undoMetadataOrganization(Long id, List<MetadataChange> changes, User user) {
        Book book = lockOwnedMetadataBook(id, user);
        var restored = new ArrayList<String>();
        var conflicts = new ArrayList<String>();
        for (MetadataChange change : changes) {
            String field = change.field();
            var current = metadataState(book, field);
            if (!Objects.equals(current.value(), change.after().value())
                    || !Objects.equals(current.source(), change.after().source())) {
                conflicts.add(field);
                continue;
            }
            try {
                restoreMetadataValue(book, field, change.before().value(), user);
            } catch (ResponseStatusException ex) {
                if (ex.getStatusCode().value() != HttpStatus.NOT_FOUND.value()) {
                    throw ex;
                }
                conflicts.add(field);
                continue;
            }
            BookMetadataSources.restore(book, field, change.before().source());
            restored.add(field);
        }
        if (!restored.isEmpty()) {
            bookRepository.save(book);
            if (restored.contains("author")) {
                authorService.synchronizeBook(book);
            }
        }
        return new MetadataUndo(List.copyOf(restored), List.copyOf(conflicts));
    }

    private Book lockOwnedMetadataBook(Long id, User user) {
        return bookRepository.findOwnedBookForUpdate(id, user)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "书籍不存在"));
    }

    private static MetadataState metadataState(Book book, String field) {
        String value = switch (field) {
            case "title" -> book.getTitle();
            case "author" -> book.getAuthor();
            case "description" -> book.getDescription();
            case "category" -> book.getCategory() == null ? null : book.getCategory().getId().toString();
            case "tags" -> BookMetadataAiService.sortedIds(book.getTags().stream().map(Tag::getId).toList());
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不支持该元信息字段");
        };
        String label = switch (field) {
            case "category" -> book.getCategory() == null ? null : book.getCategory().getName();
            case "tags" -> book.getTags().stream().map(Tag::getName).sorted().collect(Collectors.joining("、"));
            default -> value;
        };
        return new MetadataState(value, label, BookMetadataSources.read(book).get(field));
    }

    private void restoreMetadataValue(Book book, String field, String value, User user) {
        switch (field) {
            case "title" -> book.setTitle(value);
            case "author" -> book.setAuthor(value);
            case "description" -> book.setDescription(value);
            case "category" -> book.setCategory(value == null ? null
                    : categoryService.getOwnedCategory(Long.valueOf(value), user));
            case "tags" -> {
                Set<String> original = Set.of(value.split(","));
                book.setTags(book.getTags().stream()
                        .filter(tag -> original.contains(tag.getId().toString()))
                        .collect(Collectors.toCollection(LinkedHashSet::new)));
            }
            default -> throw new IllegalStateException("Unexpected metadata field");
        }
    }

    private static void applyMetadataTextEdit(BookDTO patch, MetadataEdit edit) {
        if (!BookMetadataAiService.validValue(edit.field(), edit.proposed())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "包含无效的元信息建议");
        }
        switch (edit.field()) {
            case "title" -> patch.setTitle(edit.proposed());
            case "author" -> patch.setAuthor(edit.proposed());
            case "description" -> patch.setDescription(edit.proposed());
            default -> throw new IllegalStateException("Unexpected metadata field");
        }
    }

    private static List<Long> parseMetadataIds(String value, int max) {
        if (value == null || value.isBlank() || value.length() > max * 20) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "分类或标签建议无效");
        }
        try {
            var ids = java.util.Arrays.stream(value.split(",", -1)).map(Long::valueOf).distinct().toList();
            if (ids.size() > max || ids.stream().anyMatch(id -> id <= 0)) {
                throw new NumberFormatException("Invalid option IDs");
            }
            return ids;
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "分类或标签建议无效");
        }
    }

    private BookDTO applyBookMetadata(Book book, BookDTO bookDTO) {
        String metadataSource = bookDTO.getMetadataSource() == null
                || bookDTO.getMetadataSource().isBlank()
                ? "manual"
                : bookDTO.getMetadataSource();

        if (bookDTO.getTitle() != null) {
            book.setTitle(bookDTO.getTitle());
            BookMetadataSources.mark(book, "title", metadataSource);
        }
        if (bookDTO.getSeriesName() != null) {
            com.aibook.util.BookSeriesMetadata.apply(book, bookDTO.getSeriesName(), bookDTO.getSeriesIndex());
            BookMetadataSources.mark(book, "seriesName", metadataSource);
            if (bookDTO.getSeriesIndex() != null) {
                BookMetadataSources.mark(book, "seriesIndex", metadataSource);
            }
        } else if (bookDTO.getSeriesIndex() != null) {
            com.aibook.util.BookSeriesMetadata.apply(book, book.getSeriesName(), bookDTO.getSeriesIndex());
            BookMetadataSources.mark(book, "seriesIndex", metadataSource);
        }
        if (bookDTO.getAuthor() != null) {
            book.setAuthor(bookDTO.getAuthor());
            BookMetadataSources.mark(book, "author", metadataSource);
        }
        if (bookDTO.getIsbn() != null) {
            book.setIsbn(bookDTO.getIsbn());
            BookMetadataSources.mark(book, "isbn", metadataSource);
        }
        if (bookDTO.getPublisher() != null) {
            book.setPublisher(bookDTO.getPublisher());
            BookMetadataSources.mark(book, "publisher", metadataSource);
        }
        if (bookDTO.getPublishDate() != null) {
            book.setPublishDate(bookDTO.getPublishDate());
            BookMetadataSources.mark(book, "publishDate", metadataSource);
        }
        if (bookDTO.getDescription() != null) {
            book.setDescription(bookDTO.getDescription());
            BookMetadataSources.mark(book, "description", metadataSource);
        }
        if (bookDTO.getCoverUrl() != null) {
            book.setCoverUrl(bookDTO.getCoverUrl());
            BookMetadataSources.mark(book, "coverUrl", metadataSource);
        }
        if (bookDTO.getLanguage() != null) {
            book.setLanguage(bookDTO.getLanguage());
            BookMetadataSources.mark(book, "language", metadataSource);
        }
        if (bookDTO.getRating() != null) {
            book.setRating(bookDTO.getRating());
            BookMetadataSources.mark(book, "rating", metadataSource);
        }
        if (bookDTO.getNotes() != null) book.setNotes(bookDTO.getNotes());

        bookRepository.save(book);
        authorService.synchronizeBook(book);
        return convertToDTO(book);
    }

    /**
     * 更新阅读状态
     */
    @Transactional
    public BookDTO updateReadingStatus(Long id, Book.ReadingStatus status, User user) {
        Book book = getBookEntity(id, user);

        book.setReadingStatus(status);
        bookRepository.save(book);
        return convertToDTO(book);
    }

    /**
     * 设置或清除单本书籍分类。
     */
    @Transactional
    public BookDTO updateBookCategory(Long id, Long categoryId, User user) {
        Book book = getBookEntity(id, user);
        Category category = categoryId == null
                ? null
                : categoryService.getOwnedCategory(categoryId, user);
        book.setCategory(category);
        BookMetadataSources.mark(book, "category", "manual");
        return convertToDTO(bookRepository.save(book));
    }

    /**
     * 批量设置或清除书籍分类。
     */
    @Transactional
    public List<BookDTO> updateBookCategories(
            List<Long> bookIds, Long categoryId, User user) {
        if (bookIds == null || bookIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "书籍ID列表不能为空");
        }

        Category category = categoryId == null
                ? null
                : categoryService.getOwnedCategory(categoryId, user);
        List<Book> books = bookRepository.findByIdInAndUser(bookIds, user);
        if (books.size() != bookIds.stream().distinct().count()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "部分书籍不存在或无权访问");
        }

        books.forEach(book -> {
            book.setCategory(category);
            BookMetadataSources.mark(book, "category", "manual");
        });
        return bookRepository.saveAll(books).stream()
                .map(this::convertToDTO)
                .toList();
    }

    /**
     * 替换单本书籍的全部标签。
     */
    @Transactional
    public BookDTO updateBookTags(Long id, List<Long> tagIds, User user) {
        Book book = getBookEntity(id, user);
        book.setTags(tagService.getOwnedTags(tagIds, user));
        BookMetadataSources.mark(book, "tags", "manual");
        return convertToDTO(bookRepository.save(book));
    }

    /**
     * 批量添加、移除或替换书籍标签。
     */
    @Transactional
    public List<BookDTO> updateBookTags(
            List<Long> bookIds, List<Long> tagIds, String mode, User user) {
        if (bookIds == null || bookIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "书籍ID列表不能为空");
        }

        List<Long> distinctBookIds = bookIds.stream().distinct().toList();
        List<Book> books = bookRepository.findByIdInAndUser(distinctBookIds, user);
        if (books.size() != distinctBookIds.size()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "部分书籍不存在或无权访问");
        }

        Set<Tag> tags = tagService.getOwnedTags(tagIds, user);
        String operation = mode == null ? "ADD" : mode.toUpperCase(Locale.ROOT);
        if (!Set.of("ADD", "REMOVE", "REPLACE").contains(operation)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "标签操作方式必须是 ADD、REMOVE 或 REPLACE");
        }

        books.forEach(book -> {
            switch (operation) {
                case "REMOVE" -> book.getTags().removeAll(tags);
                case "REPLACE" -> book.setTags(new java.util.LinkedHashSet<>(tags));
                default -> book.getTags().addAll(tags);
            }
            BookMetadataSources.mark(book, "tags", "manual");
        });
        return bookRepository.saveAll(books).stream()
                .map(this::convertToDTO)
                .toList();
    }

    /**
     * 转换为 DTO
     */
    public BookDTO convertToDTO(Book book) {
        return BookDTO.builder()
                .id(book.getId())
                .title(book.getTitle())
                .author(book.getAuthor())
                .seriesName(book.getSeriesName())
                .seriesIndex(book.getSeriesIndex())
                .isbn(book.getIsbn())
                .publisher(book.getPublisher())
                .publishDate(book.getPublishDate())
                .description(book.getDescription())
                .metadataSources(BookMetadataSources.read(book))
                .coverUrl(book.getCoverUrl())
                .coverHidden(book.getCoverHidden())
                .format(book.getFormat())
                .filePath(book.getFilePath())
                .sourceType(book.getSourceType() == null ? null : book.getSourceType().name())
                .sourceSiteName(book.getSourceSiteName())
                .sourcePath(book.getSourceType() == Book.SourceType.DIRECTORY_SCAN
                        ? book.getFilePath()
                        : null)
                .fileSize(book.getFileSize())
                .language(book.getLanguage())
                .sourceBookStatus(book.getSourceBookStatus())
                .rating(book.getRating())
                .readingStatus(book.getReadingStatus().name())
                .categoryId(book.getCategory() != null ? book.getCategory().getId() : null)
                .categoryName(book.getCategory() != null ? book.getCategory().getName() : null)
                .categoryPath(buildCategoryPath(book.getCategory()))
                .tags(book.getTags().stream()
                        .map(tag -> TagDTO.builder()
                                .id(tag.getId())
                                .name(tag.getName())
                                .color(tag.getColor())
                                .build())
                        .sorted(java.util.Comparator.comparing(TagDTO::getName))
                        .toList())
                .tagNames(book.getTags().stream()
                        .map(Tag::getName)
                        .sorted()
                        .collect(Collectors.toList()))
                .isFavorite(book.getIsFavorite())
                .isWanted(book.getIsWanted())
                .onShelf(Boolean.TRUE.equals(book.getOnShelf()))
                .shelfGroupId(book.getShelfGroup() == null ? null : book.getShelfGroup().getId())
                .shelfAddedAt(book.getShelfAddedAt())
                .shelfSortOrder(book.getShelfSortOrder())
                .notes(book.getNotes())
                .chapterInfo(book.getChapterInfo())
                .chapterCount(book.getChapterCount())
                .deletedAt(book.getDeletedAt())
                .createdAt(book.getCreatedAt())
                .updatedAt(book.getUpdatedAt())
                .build();
    }

    private String buildCategoryPath(Category category) {
        if (category == null) {
            return null;
        }
        List<String> names = new java.util.ArrayList<>();
        Category current = category;
        while (current != null) {
            names.add(0, current.getName());
            current = current.getParent();
        }
        return String.join(" / ", names);
    }
}
