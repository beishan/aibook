package com.aibook.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.aibook.model.entity.Book;
import com.aibook.model.entity.BookOrganizationItem;
import com.aibook.model.entity.BookOrganizationItem.Status;
import com.aibook.model.entity.BookOrganizationJob;
import com.aibook.model.entity.User;
import com.aibook.repository.BookOrganizationItemRepository;
import com.aibook.repository.BookOrganizationJobRepository;
import com.aibook.repository.BookRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

class BookOrganizationBatchServiceTest {
    private final BookOrganizationJobRepository jobs = mock(BookOrganizationJobRepository.class);
    private final BookOrganizationItemRepository items = mock(BookOrganizationItemRepository.class);
    private final BookRepository books = mock(BookRepository.class);
    private final BookService bookService = mock(BookService.class);
    private final BookMetadataAiService ai = mock(BookMetadataAiService.class);
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    private final User user = User.builder().id(1L).build();
    private final TransactionTemplate transactions = mock(TransactionTemplate.class);
    private final BookOrganizationBatchService service = new BookOrganizationBatchService(
            jobs, items, books, bookService, ai, mapper, transactions);

    @AfterEach
    void close() {
        service.close();
    }

    @Test
    void applyUsesOnlySavedSelectedFieldsAndIsIdempotent() throws Exception {
        var item = new BookOrganizationItem();
        item.setId(4L);
        item.setBook(Book.builder().id(3L).title("原书名").build());
        item.setStatus(Status.READY);
        item.setSuggestions(mapper.writeValueAsString(List.of(
                new BookMetadataAiService.Suggestion("title", "原书名", "建议书名", "来源"),
                new BookMetadataAiService.Suggestion("author", null, "建议作者", "来源"))));
        when(items.lockOwned(4L, 2L, 1L)).thenReturn(Optional.of(item));

        var change = new BookService.MetadataChange("title",
                new BookService.MetadataState("原书名", "原书名", null),
                new BookService.MetadataState("建议书名", "建议书名", "manual"));
        when(bookService.applyMetadataOrganizationWithAudit(3L,
                List.of(new BookService.MetadataEdit("title", "原书名", "建议书名")), user))
                .thenReturn(new BookService.MetadataApplication(null, List.of(change)));
        String revision = showItems(item).getFirst().suggestionRevision();
        assertThat(service.apply(2L, 4L, revision, List.of("title"), user).status()).isEqualTo(Status.APPLIED);
        assertThat(service.apply(2L, 4L, revision, List.of("title"), user).status()).isEqualTo(Status.APPLIED);
        verify(bookService).applyMetadataOrganizationWithAudit(3L,
                List.of(new BookService.MetadataEdit("title", "原书名", "建议书名")), user);
        when(bookService.undoMetadataOrganization(3L, List.of(change), user))
                .thenReturn(new BookService.MetadataUndo(List.of("title"), List.of()));

        assertThat(service.undo(2L, 4L, user).restored()).containsExactly("title");
        assertThat(service.undo(2L, 4L, user).restored()).isEmpty();
        assertThat(service.get(2L, user).items().getFirst().audit().getFirst().undoneAt()).isNotNull();
        verify(bookService).undoMetadataOrganization(3L, List.of(change), user);
    }

    @Test
    void appliesIndependentItemsAndRejectsAChangedSuggestion() throws Exception {
        var stale = readyItem(4L, 3L, "新建议");
        var valid = readyItem(5L, 6L, "建议书名");
        String revision = showItems(stale, valid).get(1).suggestionRevision();
        when(items.lockOwned(4L, 2L, 1L)).thenReturn(Optional.of(stale));
        when(items.lockOwned(5L, 2L, 1L)).thenReturn(Optional.of(valid));
        when(bookService.applyMetadataOrganizationWithAudit(6L,
                List.of(new BookService.MetadataEdit("title", "原书名", "建议书名")), user))
                .thenReturn(new BookService.MetadataApplication(null, List.of()));
        when(transactions.execute(any())).thenAnswer(invocation -> {
            TransactionCallback<?> callback = invocation.getArgument(0);
            return callback.doInTransaction(mock(TransactionStatus.class));
        });

        var outcomes = service.applyMany(2L, List.of(
                new BookOrganizationBatchService.ApplySelection(4L, "prior-review", List.of("title")),
                new BookOrganizationBatchService.ApplySelection(5L, revision, List.of("title"))), user);

        assertThat(outcomes).extracting(BookOrganizationBatchService.ApplyOutcome::status)
                .containsExactly(BookOrganizationBatchService.ApplyStatus.CONFLICT,
                        BookOrganizationBatchService.ApplyStatus.APPLIED);
        assertThat(stale.getStatus()).isEqualTo(Status.READY);
        assertThat(valid.getStatus()).isEqualTo(Status.APPLIED);
        verify(bookService).applyMetadataOrganizationWithAudit(6L,
                List.of(new BookService.MetadataEdit("title", "原书名", "建议书名")), user);
    }

    private BookOrganizationItem readyItem(Long id, Long bookId, String title) throws Exception {
        var item = new BookOrganizationItem();
        item.setId(id);
        item.setBook(Book.builder().id(bookId).title("原书名").build());
        item.setStatus(Status.READY);
        item.setSuggestions(mapper.writeValueAsString(List.of(
                new BookMetadataAiService.Suggestion("title", "原书名", title, "来源"))));
        return item;
    }

    private List<BookOrganizationBatchService.ItemView> showItems(BookOrganizationItem... entries) {
        var job = new BookOrganizationJob();
        job.setId(2L);
        when(jobs.findByIdAndUserId(2L, 1L)).thenReturn(Optional.of(job));
        when(items.findByJobIdOrderByIdAsc(2L)).thenReturn(List.of(entries));
        return service.get(2L, user).items();
    }

    @Test
    void refusesToCreateABatchWhenAnyBookIsNotOwned() {
        when(ai.defaultModel()).thenReturn("test-model");
        when(ai.isConfigured()).thenReturn(true);
        when(jobs.lockQueueOwner(1L)).thenReturn(Optional.of(user));
        when(books.findByIdInAndUser(List.of(3L, 4L), user))
                .thenReturn(List.of(Book.builder().id(3L).build()));

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.create(List.of(3L, 4L), user))
                .satisfies(error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verifyNoInteractions(bookService);
    }
}
