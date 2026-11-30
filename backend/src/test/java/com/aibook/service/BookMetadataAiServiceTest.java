package com.aibook.service;

import com.aibook.model.entity.Book;
import com.aibook.model.entity.User;
import com.aibook.model.entity.SystemConfig;
import com.aibook.repository.BookHighlightRepository;
import com.aibook.repository.BookListRepository;
import com.aibook.repository.BookRepository;
import com.aibook.repository.BookmarkRepository;
import com.aibook.repository.ReadingProgressRepository;
import com.aibook.repository.SystemConfigRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class BookMetadataAiServiceTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void savedDefaultTakesPrecedenceOverDeploymentFallback() {
        var configs = mock(SystemConfigRepository.class);
        var service = new BookMetadataAiService(mock(BookService.class), mapper, configs,
                "http://ollama:11434", "deployment-default");

        when(configs.findById(BookMetadataAiService.DEFAULT_MODEL_KEY)).thenReturn(Optional.empty());
        assertThat(service.defaultModel()).isEqualTo("deployment-default");

        when(configs.findById(BookMetadataAiService.DEFAULT_MODEL_KEY)).thenReturn(
                Optional.of(SystemConfig.builder().configValue("saved-model").build()));
        assertThat(service.defaultModel()).isEqualTo("saved-model");
        assertThat(service.isConfigured()).isTrue();
    }

    @Test
    void embeddingModelCannotBeActivatedForMetadata() {
        var metadata = mock(BookMetadataAiService.class);
        var service = new AiModelManagementService(mapper, metadata, mock(SystemConfigRepository.class),
                mock(AiModelDownloadProxyService.class), "", java.net.http.HttpClient.newHttpClient());
        try {
            assertThatExceptionOfType(ResponseStatusException.class)
                    .isThrownBy(() -> service.activateMetadataModel("embedding"))
                    .satisfies(error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
            verifyNoInteractions(metadata);
        } finally {
            service.close();
        }
    }

    @Test
    void skipsInventedAuthorAndReplacementOfTruncatedDescription() throws Exception {
        Book book = Book.builder()
                .title("山海志 第二卷 - 下载站")
                .description("书".repeat(2401))
                .build();

        var result = mapper.readTree("""
                {"title":"山海志 第二卷","author":"不存在的作者","description":"替换简介"}
                """);

        assertThat(BookMetadataAiService.suggestions(book, result)).containsExactly(
                new BookMetadataAiService.Suggestion(
                        "title", "山海志 第二卷 - 下载站", "山海志 第二卷", "山海志 第二卷 - 下载站"));
    }

    @Test
    void rejectsMalformedFieldType() throws Exception {
        Book book = Book.builder().title("山海志").build();
        var result = mapper.readTree("""
                {"title":42,"author":null,"description":null}
                """);

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> BookMetadataAiService.suggestions(book, result))
                .satisfies(error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @Test
    void rejectsWholeSelectionIfOneFieldHasChangedSincePreview() {
        BookRepository repository = mock(BookRepository.class);
        AuthorService authors = mock(AuthorService.class);
        User user = User.builder().id(1L).build();
        Book book = Book.builder().id(2L).title("山海志 - 下载站").author("人工修订").build();
        when(repository.findOwnedBookForUpdate(2L, user)).thenReturn(Optional.of(book));
        BookService service = new BookService(
                repository,
                mock(ReadingProgressRepository.class),
                mock(BookmarkRepository.class),
                mock(BookHighlightRepository.class),
                mock(BookListRepository.class),
                mock(CategoryService.class),
                mock(TagService.class),
                authors,
                mock(OperationLogService.class));

        var edits = List.of(
                new BookService.MetadataEdit("title", "山海志 - 下载站", "山海志"),
                new BookService.MetadataEdit("author", "旧作者", "模型建议"));

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.applyMetadataOrganization(2L, edits, user))
                .satisfies(error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        assertThat(book.getTitle()).isEqualTo("山海志 - 下载站");
        assertThat(book.getAuthor()).isEqualTo("人工修订");
        verifyNoInteractions(authors);
    }
}
