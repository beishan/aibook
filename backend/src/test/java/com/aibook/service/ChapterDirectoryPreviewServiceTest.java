package com.aibook.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.aibook.dto.BookTocItemDTO;
import com.aibook.model.entity.Book;
import com.aibook.model.entity.BookVersion;
import com.aibook.model.entity.User;
import com.aibook.repository.BookRepository;
import com.aibook.repository.BookVersionRepository;
import com.aibook.repository.CrawlerBookRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ChapterDirectoryPreviewServiceTest {
    @TempDir
    Path directory;

    @Test
    void appliesOnlyTheCountAndRefusesStalePreviews() throws Exception {
        Path text = Files.writeString(directory.resolve("book.txt"), "第一章\n正文");
        var user = User.builder().id(1L).build();
        var book = Book.builder().id(3L).format("txt").filePath(text.toString())
                .chapterInfo("[{\"title\":\"第一章\",\"startIndex\":0,\"endIndex\":6}]").chapterCount(2).build();
        var version = BookVersion.builder().id(4L).format("txt").filePath(text.toString())
                .chapterInfo(book.getChapterInfo()).chapterCount(2).primaryVersion(true).build();
        var books = mock(BookService.class);
        var bookRepository = mock(BookRepository.class);
        var versionRepository = mock(BookVersionRepository.class);
        var versions = mock(BookVersionService.class);
        var parsing = mock(BookParsingService.class);
        when(books.getBookEntity(3L, user)).thenReturn(book);
        when(bookRepository.findOwnedBookForUpdate(3L, user)).thenReturn(Optional.of(book));
        when(versionRepository.findByIdAndBook(4L, book)).thenReturn(Optional.of(version));
        when(versionRepository.lockByIdAndBook(4L, book)).thenReturn(Optional.of(version));
        when(versions.toReadableBook(book, version)).thenReturn(book);
        when(parsing.previewChapterDirectory(book)).thenReturn(new BookParsingService.ChapterDirectory(
                List.of(BookTocItemDTO.builder().title("第一章").build()), 1, 1, null, false));
        var service = new ChapterDirectoryPreviewService(books, versionRepository, bookRepository, versions,
                parsing, mock(StructuredPublicationService.class), mock(CrawlerBookRepository.class));

        var preview = service.preview(3L, 4L, user);
        assertThat(preview.countRevision()).isNotBlank();
        Files.writeString(text, "第一章\n不同长度的正文");
        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.applyCount(3L, 4L, preview.countRevision(), user))
                .satisfies(error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));

        String rawDirectory = book.getChapterInfo();
        var refreshed = service.preview(3L, 4L, user);
        assertThat(service.applyCount(3L, 4L, refreshed.countRevision(), user).chapterCount()).isEqualTo(1);
        assertThat(book.getChapterCount()).isEqualTo(1);
        assertThat(version.getChapterCount()).isEqualTo(1);
        assertThat(book.getChapterInfo()).isEqualTo(rawDirectory);
        assertThat(version.getChapterInfo()).isEqualTo(rawDirectory);
    }
}
