package com.aibook.service;

import com.aibook.dto.BookTocItemDTO;
import com.aibook.model.entity.Book;
import com.aibook.model.entity.BookVersion;
import com.aibook.model.entity.User;
import com.aibook.repository.BookVersionRepository;
import com.aibook.repository.BookRepository;
import com.aibook.repository.CrawlerBookRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Semaphore;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ChapterDirectoryPreviewService {
    private static final int PREVIEW_LIMIT = 100;
    private static final Set<String> FILE_FORMATS = Set.of("txt", "md", "epub");

    private final BookService books;
    private final BookVersionRepository versionRepository;
    private final BookRepository bookRepository;
    private final BookVersionService versions;
    private final BookParsingService parsing;
    private final StructuredPublicationService structured;
    private final CrawlerBookRepository crawlerBooks;
    private final Semaphore previewSlot = new Semaphore(1);

    public record Preview(Long versionId, String versionName, String format, Integer storedChapterCount,
                          Integer storedDirectoryCount, int directoryCount, Integer readableChapterCount,
                          Integer spineItemCount, Integer sourceChapterCount, Boolean differsFromSaved,
                          List<BookTocItemDTO> entries, String countRevision) {}

    public record CountUpdate(Long versionId, int chapterCount) {}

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

    @Transactional
    public CountUpdate applyCount(Long bookId, Long versionId, String revision, User user) {
        if (versionId == null || versionId <= 0 || revision == null || !revision.matches("[0-9a-f]{64}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请先预览可应用的章节数");
        }
        if (!previewSlot.tryAcquire()) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "有其他目录正在解析，请稍后重试");
        }
        try {
            Book book = bookRepository.findOwnedBookForUpdate(bookId, user)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "书籍不存在"));
            BookVersion version = versionRepository.lockByIdAndBook(versionId, book)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "书籍版本不存在"));
            Preview checked = previewVersion(book, version, user);
            if (!revision.equals(checked.countRevision())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "目录或文件已变化，请重新预览");
            }
            int count = checked.directoryCount();
            version.setChapterCount(count);
            if (Boolean.TRUE.equals(version.getPrimaryVersion())) {
                book.setChapterCount(count);
            }
            return new CountUpdate(versionId, count);
        } finally {
            previewSlot.release();
        }
    }

    private Preview previewVersion(Book book, BookVersion version, User user) {
        String format = version.getFormat() == null ? "" : version.getFormat().toLowerCase(Locale.ROOT);
        BookParsingService.ChapterDirectory directory;
        boolean text = "txt".equals(format) || "md".equals(format);
        String before = text ? fileState(version.getFilePath()) : null;
        if (structured.supports(version)) {
            var items = structured.tableOfContents(version);
            directory = new BookParsingService.ChapterDirectory(items, null, items.size(), null, null);
        } else if (FILE_FORMATS.contains(format) && version.getFilePath() != null) {
            directory = parsing.previewChapterDirectory(versions.toReadableBook(book, version));
        } else {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "该版本暂不支持目录整理预览");
        }
        String revision = text && before != null && before.equals(fileState(version.getFilePath()))
                ? countRevision(book, version, directory, before) : null;
        return new Preview(version.getId(), version.getDisplayName(), format, version.getChapterCount(),
                directory.previousItemCount(), directory.items().size(), directory.readableChapterCount(),
                directory.spineItemCount(), sourceChapterCount(version, user), directory.differsFromSaved(),
                directory.items().stream().limit(PREVIEW_LIMIT).toList(), revision);
    }

    private static String countRevision(Book book, BookVersion version,
                                        BookParsingService.ChapterDirectory directory, String fileState) {
        if (!Boolean.FALSE.equals(directory.differsFromSaved()) || directory.items().isEmpty()
                || Objects.equals(version.getChapterCount(), directory.items().size())) {
            return null;
        }
        if (Boolean.TRUE.equals(version.getPrimaryVersion())
                && (!Objects.equals(book.getFilePath(), version.getFilePath())
                    || !Objects.equals(book.getFormat(), version.getFormat())
                    || !Objects.equals(book.getChapterInfo(), version.getChapterInfo())
                    || !Objects.equals(book.getChapterCount(), version.getChapterCount()))) {
            return null;
        }
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            var snapshot = List.of(version.getId().toString(), version.getFilePath(), fileState,
                    version.getFormat(), Objects.toString(version.getChapterCount(), ""),
                    version.getChapterInfo(), Integer.toString(directory.items().size()),
                    Boolean.toString(Boolean.TRUE.equals(version.getPrimaryVersion())));
            for (String value : snapshot) {
                byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
                digest.update(java.nio.ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
                digest.update(bytes);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String fileState(String filePath) {
        if (filePath == null) {
            return null;
        }
        try {
            BasicFileAttributes attributes = Files.readAttributes(Path.of(filePath), BasicFileAttributes.class);
            return attributes.size() + ":" + attributes.lastModifiedTime() + ":" + attributes.fileKey();
        } catch (IOException ex) {
            return null;
        }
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
