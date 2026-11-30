package com.aibook.service;

import com.aibook.dto.BookTocItemDTO;
import com.aibook.model.entity.Book;
import com.aibook.model.entity.BookVersion;
import com.aibook.model.entity.User;
import com.aibook.repository.BookVersionRepository;
import com.aibook.repository.CrawlerBookRepository;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Semaphore;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ChapterDirectoryPreviewService {
    private static final int PREVIEW_LIMIT = 100;
    private static final Set<String> FILE_FORMATS = Set.of("txt", "md", "epub");

    private final BookService books;
    private final BookVersionRepository versionRepository;
    private final BookVersionService versions;
    private final BookParsingService parsing;
    private final StructuredPublicationService structured;
    private final CrawlerBookRepository crawlerBooks;
    private final Semaphore previewSlot = new Semaphore(1);

    public record Preview(Long versionId, String versionName, String format, Integer storedChapterCount,
                          Integer storedDirectoryCount, int directoryCount, Integer readableChapterCount,
                          Integer spineItemCount, Integer sourceChapterCount, Boolean differsFromSaved,
                          List<BookTocItemDTO> entries) {}

    public Preview preview(Long bookId, Long versionId, User user) {
        Book book = books.getBookEntity(bookId, user);
        BookVersion version = versionRepository.findByIdAndBook(versionId, book)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "书籍版本不存在"));
        if (!previewSlot.tryAcquire()) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "有其他目录正在解析，请稍后重试");
        }
        try {
            return previewVersion(book, version, user);
        } finally {
            previewSlot.release();
        }
    }

    private Preview previewVersion(Book book, BookVersion version, User user) {
        String format = version.getFormat() == null ? "" : version.getFormat().toLowerCase(Locale.ROOT);
        BookParsingService.ChapterDirectory directory;
        if (structured.supports(version)) {
            var items = structured.tableOfContents(version);
            directory = new BookParsingService.ChapterDirectory(items, null, items.size(), null, null);
        } else if (FILE_FORMATS.contains(format) && version.getFilePath() != null) {
            directory = parsing.previewChapterDirectory(versions.toReadableBook(book, version));
        } else {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "该版本暂不支持目录整理预览");
        }
        return new Preview(version.getId(), version.getDisplayName(), format, version.getChapterCount(),
                directory.previousItemCount(), directory.items().size(), directory.readableChapterCount(),
                directory.spineItemCount(), sourceChapterCount(version, user), directory.differsFromSaved(),
                directory.items().stream().limit(PREVIEW_LIMIT).toList());
    }

    private Integer sourceChapterCount(BookVersion version, User user) {
        if (!"CRAWLER".equalsIgnoreCase(version.getSourceType()) || version.getSourceId() == null) {
            return null;
        }
        try {
            long id = Long.parseLong(version.getSourceId());
            return crawlerBooks.findByIdAndSiteUser(id, user)
                    .map(source -> source.getChapterCount())
                    .filter(count -> count > 0)
                    .orElse(null);
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
