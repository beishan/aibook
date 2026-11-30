package com.aibook.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.aibook.model.entity.Book;
import com.aibook.model.entity.BookOrganizationItem;
import com.aibook.model.entity.BookOrganizationItem.Status;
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
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

class BookOrganizationBatchServiceTest {
    private final BookOrganizationJobRepository jobs = mock(BookOrganizationJobRepository.class);
    private final BookOrganizationItemRepository items = mock(BookOrganizationItemRepository.class);
    private final BookRepository books = mock(BookRepository.class);
    private final BookService bookService = mock(BookService.class);
    private final BookMetadataAiService ai = mock(BookMetadataAiService.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private final User user = User.builder().id(1L).build();
    private final BookOrganizationBatchService service = new BookOrganizationBatchService(
            jobs, items, books, bookService, ai, mapper, mock(TransactionTemplate.class));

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

        assertThat(service.apply(2L, 4L, List.of("title"), user).status()).isEqualTo(Status.APPLIED);
        assertThat(service.apply(2L, 4L, List.of("title"), user).status()).isEqualTo(Status.APPLIED);
        verify(bookService).applyMetadataOrganization(3L,
                List.of(new BookService.MetadataEdit("title", "原书名", "建议书名")), user);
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
