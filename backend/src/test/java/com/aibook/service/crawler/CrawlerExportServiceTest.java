package com.aibook.service.crawler;

import com.aibook.model.entity.Book;
import com.aibook.model.entity.BookVersion;
import com.aibook.model.entity.Category;
import com.aibook.model.entity.CrawlerBook;
import com.aibook.model.entity.CrawlerBookExport;
import com.aibook.model.entity.CrawlerChapter;
import com.aibook.model.entity.CrawlerSite;
import com.aibook.model.entity.User;
import com.aibook.model.entity.Tag;
import com.aibook.model.entity.VersionReadingProgress;
import com.aibook.model.entity.LibraryChapter;
import com.aibook.repository.BookRepository;
import com.aibook.repository.BookVersionRepository;
import com.aibook.repository.CategoryRepository;
import com.aibook.repository.CrawlerBookExportRepository;
import com.aibook.repository.CrawlerBookRepository;
import com.aibook.repository.CrawlerChapterRepository;
import com.aibook.repository.VersionReadingProgressRepository;
import com.aibook.repository.LibraryChapterRepository;
import com.aibook.repository.TagRepository;
import com.aibook.service.OperationLogService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.ZipFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CrawlerExportServiceTest {
    @TempDir Path temporaryDirectory;

    @Test
    void addsToSavedLibrariesAfterSuccessfulImportAndSkipsIncompleteBooks() {
        User user = User.builder().id(1L).build();
        CrawlerBook book = book(user);
        book.setCrawlStatus(CrawlerBook.CrawlStatus.COMPLETED);
        book.setAutoImportEnabled(true);
        book.setAutoImportLibraryIds("7,8");
        CrawlerExportService service = spy(service(mock(CrawlerManagementService.class),
                mock(CrawlerChapterRepository.class), mock(CrawlerBookExportRepository.class)));
        CrawlerBookRepository repository = (CrawlerBookRepository)
                ReflectionTestUtils.getField(service, "crawlerBookRepository");
        var targets = mock(CrawlerImportLibrariesService.class);
        ReflectionTestUtils.setField(service, "importLibrariesService", targets);
        when(repository.findForLibraryImport(3L, user)).thenReturn(Optional.of(book));
        doReturn(9L).when(service).importLibrary(eq(user), eq(3L), anyList());
        assertThat(service.autoImportCompleted(user, 3L)).isEqualTo(9L);
        verify(targets).addCompleted(user, 9L, List.of(7L, 8L));
        clearInvocations(targets);
        book.setCrawlStatus(CrawlerBook.CrawlStatus.PARTIAL_SUCCESS);
        assertThat(service.autoImportCompleted(user, 3L)).isNull();
        verifyNoInteractions(targets);
        book.setCrawlStatus(CrawlerBook.CrawlStatus.COMPLETED);
        doThrow(new IllegalStateException("入库失败")).when(service).importLibrary(eq(user), eq(3L), anyList());
        assertThatThrownBy(() -> service.autoImportCompleted(user, 3L)).hasMessage("入库失败");
        verifyNoInteractions(targets);
    }

    @Test
    void importsMatchedCompletedBookWithSiteFormatsAndPrefersExplicitBookSettings() {
        User user = User.builder().id(1L).build();
        CrawlerBook book = book(user);
        book.setCrawlStatus(CrawlerBook.CrawlStatus.COMPLETED);
        book.setBookName("神话传说");
        book.setChapterCount(11);
        book.getSite().setAutoImportRulesJson("""
                {"enabled":true,"formats":["TXT","EPUB"],"rules":[
                  {"name":"神话","expressions":[
                    {"type":"KEYWORD","values":["神话","传说"]},
                    {"type":"CHAPTER_COUNT","comparison":"GT","chapterCount":10}
                  ]}
                ]}
                """);
        CrawlerExportService service = spy(service(mock(CrawlerManagementService.class),
                mock(CrawlerChapterRepository.class), mock(CrawlerBookExportRepository.class)));
        CrawlerBookRepository repository = (CrawlerBookRepository)
                ReflectionTestUtils.getField(service, "crawlerBookRepository");
        when(repository.findForLibraryImport(3L, user)).thenReturn(Optional.of(book));
        doReturn(9L).when(service).importLibrary(eq(user), eq(3L), anyList());

        assertThat(service.autoImportCompleted(user, 3L)).isEqualTo(9L);
        verify(service).importLibrary(user, 3L, List.of("TXT", "EPUB"));
        book.setAutoImportEnabled(true);
        book.setAutoImportFormats("STRUCTURED");
        assertThat(service.autoImportCompleted(user, 3L)).isEqualTo(9L);
        verify(service).importLibrary(user, 3L, List.of("STRUCTURED"));
    }

    @Test
    void skipsUnmatchedOrIncompleteBooksAndUsesLatestRulesOnTheNextCompletion() {
        User user = User.builder().id(1L).build();
        CrawlerBook book = book(user);
        book.setAutoImportEnabled(false);
        book.setCrawlStatus(CrawlerBook.CrawlStatus.COMPLETED);
        book.getSite().setAutoImportRulesJson("""
                {"enabled":true,"formats":["STRUCTURED"],"rules":[
                  {"name":"章节","expressions":[
                    {"type":"CHAPTER_COUNT","comparison":"GT","chapterCount":20}
                  ]}
                ]}
                """);
        CrawlerExportService service = spy(service(mock(CrawlerManagementService.class),
                mock(CrawlerChapterRepository.class), mock(CrawlerBookExportRepository.class)));
        CrawlerBookRepository repository = (CrawlerBookRepository)
                ReflectionTestUtils.getField(service, "crawlerBookRepository");
        when(repository.findForLibraryImport(3L, user)).thenReturn(Optional.of(book));

        assertThat(service.autoImportCompleted(user, 3L)).isNull();
        book.setChapterCount(21);
        book.setCrawlStatus(CrawlerBook.CrawlStatus.PARTIAL_SUCCESS);
        assertThat(service.autoImportCompleted(user, 3L)).isNull();
        verify(service, never()).importLibrary(any(), anyLong(), anyList());
        book.setCrawlStatus(CrawlerBook.CrawlStatus.COMPLETED);
        doReturn(9L).when(service).importLibrary(user, 3L, List.of("STRUCTURED"));
        assertThat(service.autoImportCompleted(user, 3L)).isEqualTo(9L);
        verify(service).importLibrary(user, 3L, List.of("STRUCTURED"));
    }

    @Test
    void autoImportStillRejectsAnUnownedBook() {
        CrawlerExportService service = service(mock(CrawlerManagementService.class),
                mock(CrawlerChapterRepository.class), mock(CrawlerBookExportRepository.class));
        assertThatThrownBy(() -> service.autoImportCompleted(User.builder().id(2L).build(), 3L))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("不存在");
    }

    @Test
    void generatesPartialBookUsingOnlyChaptersWithContent() throws Exception {
        User user = User.builder().id(1L).username("owner").build();
        CrawlerBook book = book(user);
        CrawlerChapter available = CrawlerChapter.builder().crawlerBook(book).chapterIndex(0)
                .chapterName("第一章").content("第一章正文").build();
        CrawlerChapter missing = CrawlerChapter.builder().crawlerBook(book).chapterIndex(1)
                .chapterName("第二章").content(" ").build();
        CrawlerManagementService management = mock(CrawlerManagementService.class);
        CrawlerChapterRepository chapters = mock(CrawlerChapterRepository.class);
        CrawlerBookExportRepository exports = mock(CrawlerBookExportRepository.class);
        when(management.ownedBook(user, 3L)).thenReturn(book);
        when(chapters.findByCrawlerBookOrderByChapterIndexAsc(book)).thenReturn(List.of(available, missing));
        when(exports.findByCrawlerBookAndFormat(book, "TXT")).thenReturn(Optional.empty());
        when(exports.save(any(CrawlerBookExport.class))).thenAnswer(invocation -> {
            CrawlerBookExport saved = invocation.getArgument(0);
            saved.setId(9L);
            return saved;
        });
        CrawlerExportService service = service(management, chapters, exports);

        var result = service.generate(user, 3L, List.of("TXT"));

        assertThat(result).singleElement().extracting(item -> item.format()).isEqualTo("TXT");
        String text = Files.readString(temporaryDirectory.resolve("exports/3.txt"));
        assertThat(text).contains("第一章", "第一章正文").doesNotContain("第二章");
    }

    @Test
    void rejectsExportWhenNoChapterHasContent() {
        User user = User.builder().id(1L).username("owner").build();
        CrawlerBook book = book(user);
        CrawlerManagementService management = mock(CrawlerManagementService.class);
        CrawlerChapterRepository chapters = mock(CrawlerChapterRepository.class);
        when(management.ownedBook(user, 3L)).thenReturn(book);
        when(chapters.findByCrawlerBookOrderByChapterIndexAsc(book)).thenReturn(List.of(
                CrawlerChapter.builder().crawlerBook(book).chapterName("空章节").content(null).build()));
        CrawlerExportService service = service(management, chapters, mock(CrawlerBookExportRepository.class));

        assertThatThrownBy(() -> service.generate(user, 3L, List.of("EPUB")))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("没有可用正文");
    }

    @Test
    void reusesUnchangedEpubAndUsesStableChapterNames() throws Exception {
        User user = User.builder().id(1L).username("owner").build();
        CrawlerBook book = book(user);
        book.setExternalBookId("book-3");
        CrawlerChapter chapter = CrawlerChapter.builder().crawlerBook(book).chapterIndex(0)
                .externalChapterId("chapter-100").chapterUrl("https://example.com/100")
                .chapterName("第一章").content("正文").contentHash("content-1").build();
        CrawlerManagementService management = mock(CrawlerManagementService.class);
        CrawlerChapterRepository chapters = mock(CrawlerChapterRepository.class);
        CrawlerBookExportRepository exports = mock(CrawlerBookExportRepository.class);
        AtomicReference<CrawlerBookExport> savedExport = new AtomicReference<>();
        when(management.ownedBook(user, 3L)).thenReturn(book);
        when(chapters.findByCrawlerBookOrderByChapterIndexAsc(book)).thenReturn(List.of(chapter));
        when(exports.findByCrawlerBookAndFormat(book, "EPUB"))
                .thenAnswer(invocation -> Optional.ofNullable(savedExport.get()));
        when(exports.save(any(CrawlerBookExport.class))).thenAnswer(invocation -> {
            CrawlerBookExport saved = invocation.getArgument(0);
            saved.setId(9L);
            savedExport.set(saved);
            return saved;
        });
        CrawlerExportService service = service(management, chapters, exports);

        service.generate(user, 3L, List.of("EPUB"));
        service.generate(user, 3L, List.of("EPUB"));

        verify(exports, times(1)).save(any(CrawlerBookExport.class));
        try (ZipFile zip = new ZipFile(temporaryDirectory.resolve("exports/3.epub").toFile())) {
            assertThat(zip.stream().map(entry -> entry.getName()))
                    .anyMatch(name -> name.matches("OEBPS/chapter-[a-f0-9]{20}\\.xhtml"))
                    .noneMatch(name -> name.equals("OEBPS/chapter-0001.xhtml"));
            String opf = new String(zip.getInputStream(zip.getEntry("OEBPS/content.opf")).readAllBytes());
            assertThat(opf).contains("urn:uuid:").doesNotContain("null</dc:identifier>");
        }
    }

    @Test
    void publishesNewPrimaryVersionAndMigratesReadingProgress() {
        User user = User.builder().id(1L).username("owner").build();
        Book libraryBook = Book.builder().id(20L).user(user).title("旧书名").author("旧作者")
                .format("epub").filePath("old.epub").fileHash("old-hash").chapterCount(1).build();
        com.aibook.util.BookMetadataSources.mark(libraryBook, List.of("title", "author"), "manual");
        CrawlerBook crawlerBook = book(user);
        crawlerBook.setExternalBookId("book-3");
        crawlerBook.setFavorite(true);
        com.aibook.model.entity.BookList selectedList = com.aibook.model.entity.BookList.builder()
                .id(8L).name("待读").user(user).build();
        crawlerBook.getBookLists().add(selectedList);
        crawlerBook.setLibraryBook(libraryBook);
        CrawlerChapter chapter = CrawlerChapter.builder().crawlerBook(crawlerBook).chapterIndex(0)
                .externalChapterId("chapter-1").chapterUrl("https://example.com/chapter-1")
                .chapterName("第一章").content("更新后的正文").contentHash("new-content").build();
        BookVersion oldVersion = BookVersion.builder().id(21L).book(libraryBook).format("epub")
                .filePath("old.epub").fileHash("old-hash").primaryVersion(true)
                .sourceType("CRAWLER").sourceId("3").build();
        VersionReadingProgress oldProgress = VersionReadingProgress.builder().user(user).version(oldVersion)
                .currentChapter("epubcfi(/6/2)").currentChapterTitle("第一章").totalProgress(42).build();
        CrawlerManagementService management = mock(CrawlerManagementService.class);
        CrawlerChapterRepository chapters = mock(CrawlerChapterRepository.class);
        CrawlerBookExportRepository exports = mock(CrawlerBookExportRepository.class);
        CrawlerBookRepository crawlerBooks = mock(CrawlerBookRepository.class);
        BookRepository books = mock(BookRepository.class);
        com.aibook.repository.BookListRepository bookLists = mock(com.aibook.repository.BookListRepository.class);
        BookVersionRepository versions = mock(BookVersionRepository.class);
        VersionReadingProgressRepository progresses = mock(VersionReadingProgressRepository.class);
        AtomicReference<CrawlerBookExport> savedExport = new AtomicReference<>();
        AtomicReference<BookVersion> newVersion = new AtomicReference<>();
        when(management.ownedBook(user, 3L)).thenReturn(crawlerBook);
        when(books.findOwnedBookForUpdate(20L, user)).thenReturn(Optional.of(libraryBook));
        when(chapters.findByCrawlerBookOrderByChapterIndexAsc(crawlerBook)).thenReturn(List.of(chapter));
        when(exports.findByCrawlerBookAndFormat(crawlerBook, "EPUB"))
                .thenAnswer(invocation -> Optional.ofNullable(savedExport.get()));
        when(exports.save(any(CrawlerBookExport.class))).thenAnswer(invocation -> {
            CrawlerBookExport saved = invocation.getArgument(0); saved.setId(30L); savedExport.set(saved); return saved;
        });
        when(versions.findByBookOrderByPrimaryVersionDescCreatedAtAsc(libraryBook)).thenAnswer(invocation ->
                newVersion.get() == null ? List.of(oldVersion) : List.of(newVersion.get(), oldVersion));
        when(versions.findByFileHash(anyString())).thenReturn(Optional.empty());
        when(versions.save(any(BookVersion.class))).thenAnswer(invocation -> {
            BookVersion saved = invocation.getArgument(0);
            if (saved.getId() == null) { saved.setId(22L); newVersion.set(saved); }
            return saved;
        });
        when(progresses.findByUserAndVersion(user, oldVersion)).thenReturn(Optional.of(oldProgress));
        CrawlerExportService service = new CrawlerExportService(management, chapters, exports,
                crawlerBooks, books, bookLists,
                mock(LibraryChapterRepository.class),
                mock(CategoryRepository.class), mock(TagRepository.class),
                versions, progresses, mock(OperationLogService.class));
        ReflectionTestUtils.setField(service, "storagePath", temporaryDirectory.toString());
        ReflectionTestUtils.setField(service, "uploadPath", temporaryDirectory.resolve("uploads").toString());

        int published = service.syncImportedBook(user, crawlerBook.getId());

        assertThat(published).isEqualTo(1);
        assertThat(oldVersion.getPrimaryVersion()).isFalse();
        assertThat(newVersion.get()).isNotNull();
        assertThat(newVersion.get().getPrimaryVersion()).isTrue();
        assertThat(libraryBook.getFilePath()).isEqualTo(newVersion.get().getFilePath());
        assertThat(libraryBook.getChapterCount()).isEqualTo(1);
        assertThat(libraryBook.getTitle()).isEqualTo("旧书名");
        assertThat(libraryBook.getAuthor()).isEqualTo("旧作者");
        assertThat(libraryBook.getIsFavorite()).isTrue();
        assertThat(selectedList.getBooks()).containsExactly(libraryBook);
        verify(bookLists).save(selectedList);
        verify(progresses).save(argThat(progress -> progress.getVersion() == newVersion.get()
                && progress.getTotalProgress() == 42 && "第一章".equals(progress.getCurrentChapterTitle())));
    }

    @Test
    void importsSelectedFormatsAsVersionsOfOneLibraryBook() {
        User user = User.builder().id(1L).username("owner").build();
        CrawlerBook crawlerBook = book(user);
        crawlerBook.setCategory("都市");
        crawlerBook.setTags("后宫\nNTR\n后宫");
        crawlerBook.setBookStatus("连载中");
        CrawlerChapter chapter = CrawlerChapter.builder().crawlerBook(crawlerBook).chapterIndex(0)
                .chapterName("第一章").content("正文").contentHash("content-1").build();
        CrawlerManagementService management = mock(CrawlerManagementService.class);
        CrawlerChapterRepository chapters = mock(CrawlerChapterRepository.class);
        CrawlerBookExportRepository exports = mock(CrawlerBookExportRepository.class);
        CrawlerBookRepository crawlerBooks = mock(CrawlerBookRepository.class);
        BookRepository books = mock(BookRepository.class);
        CategoryRepository categories = mock(CategoryRepository.class);
        TagRepository tags = mock(TagRepository.class);
        BookVersionRepository versions = mock(BookVersionRepository.class);
        Map<String, CrawlerBookExport> savedExports = new HashMap<>();
        List<BookVersion> savedVersions = new ArrayList<>();
        when(crawlerBooks.findForLibraryImport(3L, user)).thenReturn(Optional.of(crawlerBook));
        when(crawlerBooks.linkLibraryBook(eq(3L), eq(user), any(Book.class),
                eq(CrawlerBook.ImportStatus.IMPORTED))).thenReturn(1);
        when(management.ownedBook(user, 3L)).thenReturn(crawlerBook);
        when(chapters.findByCrawlerBookOrderByChapterIndexAsc(crawlerBook)).thenReturn(List.of(chapter));
        when(exports.findByCrawlerBookAndFormat(eq(crawlerBook), anyString()))
                .thenAnswer(invocation -> Optional.ofNullable(savedExports.get(invocation.getArgument(1))));
        when(exports.save(any(CrawlerBookExport.class))).thenAnswer(invocation -> {
            CrawlerBookExport saved = invocation.getArgument(0);
            saved.setId((long) savedExports.size() + 1);
            savedExports.put(saved.getFormat(), saved);
            return saved;
        });
        when(books.save(any(Book.class))).thenAnswer(invocation -> {
            Book saved = invocation.getArgument(0); saved.setId(20L); return saved;
        });
        when(books.findByFileHash(anyString())).thenReturn(Optional.empty());
        when(categories.findFirstByUserAndNameIgnoreCase(user, "都市")).thenReturn(Optional.empty());
        when(categories.save(any(Category.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(tags.save(any(Tag.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(versions.findByFileHash(anyString())).thenReturn(Optional.empty());
        when(versions.findByBookOrderByPrimaryVersionDescCreatedAtAsc(any(Book.class)))
                .thenAnswer(invocation -> List.copyOf(savedVersions));
        when(versions.save(any(BookVersion.class))).thenAnswer(invocation -> {
            BookVersion saved = invocation.getArgument(0);
            if (saved.getId() == null) saved.setId(30L + savedVersions.size());
            if (!savedVersions.contains(saved)) savedVersions.add(saved);
            return saved;
        });
        CrawlerExportService service = new CrawlerExportService(management, chapters, exports,
                crawlerBooks, books, mock(com.aibook.repository.BookListRepository.class),
                mock(LibraryChapterRepository.class), categories, tags,
                versions, mock(VersionReadingProgressRepository.class),
                mock(OperationLogService.class));
        ReflectionTestUtils.setField(service, "storagePath", temporaryDirectory.toString());
        ReflectionTestUtils.setField(service, "uploadPath", temporaryDirectory.resolve("uploads").toString());

        Long libraryBookId = service.importLibrary(user, crawlerBook.getId(), List.of("txt", "EPUB", "TXT"));

        assertThat(libraryBookId).isEqualTo(20L);
        assertThat(savedVersions).extracting(BookVersion::getFormat).containsExactlyInAnyOrder("epub", "txt");
        assertThat(savedVersions).filteredOn(BookVersion::getPrimaryVersion).singleElement()
                .extracting(BookVersion::getFormat).isEqualTo("epub");
        assertThat(crawlerBook.getLibraryBook()).isNotNull();
        assertThat(crawlerBook.getLibraryBook().getCategory().getName()).isEqualTo("都市");
        assertThat(crawlerBook.getLibraryBook().getTags()).isEmpty();
        assertThat(crawlerBook.getLibraryBook().getSourceBookStatus()).isEqualTo("连载中");
        verify(crawlerBooks).save(crawlerBook);
    }

    @Test
    void importsStructuredSnapshotWithoutGeneratingBookFile() {
        User user = User.builder().id(1L).username("owner").build();
        CrawlerBook crawlerBook = book(user);
        crawlerBook.setExternalBookId("book-3");
        CrawlerChapter first = CrawlerChapter.builder().crawlerBook(crawlerBook)
                .externalChapterId("chapter-1").chapterIndex(1).chapterName("第一章")
                .content("正文一").contentHash("hash-1").wordCount(3).build();
        CrawlerChapter second = CrawlerChapter.builder().crawlerBook(crawlerBook)
                .externalChapterId("chapter-2").chapterIndex(2).chapterName("第二章")
                .content("正文二").contentHash("hash-2").wordCount(3).build();
        CrawlerManagementService management = mock(CrawlerManagementService.class);
        CrawlerChapterRepository chapters = mock(CrawlerChapterRepository.class);
        CrawlerBookExportRepository exports = mock(CrawlerBookExportRepository.class);
        CrawlerBookRepository crawlerBooks = mock(CrawlerBookRepository.class);
        BookRepository books = mock(BookRepository.class);
        BookVersionRepository versions = mock(BookVersionRepository.class);
        LibraryChapterRepository libraryChapters = mock(LibraryChapterRepository.class);
        AtomicReference<Book> savedBook = new AtomicReference<>();
        AtomicReference<BookVersion> savedVersion = new AtomicReference<>();
        AtomicReference<List<LibraryChapter>> snapshot = new AtomicReference<>();
        crawlerBook.setCrawledChapterCount(0);
        crawlerBook.setImportStatus(CrawlerBook.ImportStatus.READY);
        when(crawlerBooks.findForLibraryImport(3L, user)).thenReturn(Optional.of(crawlerBook));
        when(crawlerBooks.linkLibraryBook(eq(3L), eq(user), any(Book.class),
                eq(CrawlerBook.ImportStatus.IMPORTED))).thenReturn(1);
        when(management.ownedBook(user, 3L)).thenReturn(crawlerBook);
        when(chapters.findByCrawlerBookOrderByChapterIndexAsc(crawlerBook))
                .thenReturn(List.of(first, second));
        when(books.save(any(Book.class))).thenAnswer(invocation -> {
            Book value = invocation.getArgument(0); value.setId(20L); savedBook.set(value); return value;
        });
        when(versions.save(any(BookVersion.class))).thenAnswer(invocation -> {
            BookVersion value = invocation.getArgument(0); value.setId(30L); savedVersion.set(value); return value;
        });
        when(libraryChapters.saveAll(anyList())).thenAnswer(invocation -> {
            snapshot.set(new ArrayList<>(invocation.getArgument(0))); return invocation.getArgument(0);
        });
        CrawlerExportService service = new CrawlerExportService(management, chapters, exports,
                crawlerBooks, books, mock(com.aibook.repository.BookListRepository.class),
                libraryChapters, mock(CategoryRepository.class),
                mock(TagRepository.class), versions, mock(VersionReadingProgressRepository.class),
                mock(OperationLogService.class));

        Long bookId = service.importLibrary(user, crawlerBook.getId(), List.of("STRUCTURED"));

        assertThat(bookId).isEqualTo(20L);
        assertThat(savedBook.get().getFormat()).isEqualTo("structured");
        assertThat(savedBook.get().getFilePath()).startsWith("structured://crawler/3/");
        assertThat(savedVersion.get().getPrimaryVersion()).isTrue();
        assertThat(snapshot.get()).extracting(LibraryChapter::getTitle)
                .containsExactly("第一章", "第二章");
        assertThat(snapshot.get()).extracting(LibraryChapter::getChapterIndex)
                .containsExactly(0, 1);
        verifyNoInteractions(exports);
    }

    @Test
    void recoversLostLibraryLinkAndRepeatedImportDoesNotCreateDuplicateVersions() {
        User user = User.builder().id(1L).username("owner").build();
        CrawlerBook crawlerBook = book(user);
        crawlerBook.setExternalBookId("book-3");
        Book libraryBook = Book.builder().id(20L).user(user).title("已入库书籍")
                .format("structured").build();
        CrawlerChapter chapter = CrawlerChapter.builder().crawlerBook(crawlerBook)
                .chapterIndex(0).chapterName("第一章").content("正文").build();
        CrawlerManagementService management = mock(CrawlerManagementService.class);
        CrawlerBookRepository crawlerBooks = mock(CrawlerBookRepository.class);
        CrawlerChapterRepository chapters = mock(CrawlerChapterRepository.class);
        BookRepository books = mock(BookRepository.class);
        BookVersionRepository versions = mock(BookVersionRepository.class);
        CrawlerExportService service = new CrawlerExportService(management, chapters,
                mock(CrawlerBookExportRepository.class), crawlerBooks, books,
                mock(com.aibook.repository.BookListRepository.class), mock(LibraryChapterRepository.class),
                mock(CategoryRepository.class), mock(TagRepository.class), versions,
                mock(VersionReadingProgressRepository.class), mock(OperationLogService.class));
        String hash = ReflectionTestUtils.invokeMethod(service, "structuredHash", crawlerBook, List.of(chapter));
        BookVersion version = BookVersion.builder().id(30L).book(libraryBook).format("structured")
                .sourceType("CRAWLER").sourceId("3").fileHash(hash).primaryVersion(true).build();
        when(crawlerBooks.findForLibraryImport(3L, user)).thenReturn(Optional.of(crawlerBook));
        when(management.ownedBook(user, 3L)).thenReturn(crawlerBook);
        when(chapters.findByCrawlerBookOrderByChapterIndexAsc(crawlerBook)).thenReturn(List.of(chapter));
        when(versions.findByBookUserAndSourceTypeAndSourceIdOrderByIdDesc(user, "CRAWLER", "3"))
                .thenReturn(List.of(version));
        when(versions.findByBookOrderByPrimaryVersionDescCreatedAtAsc(libraryBook)).thenReturn(List.of(version));
        when(crawlerBooks.linkLibraryBook(3L, user, libraryBook, CrawlerBook.ImportStatus.IMPORTED))
                .thenReturn(1);

        assertThat(service.importLibrary(user, 3L, List.of("STRUCTURED"))).isEqualTo(20L);
        assertThat(service.importLibrary(user, 3L, List.of("STRUCTURED"))).isEqualTo(20L);

        assertThat(crawlerBook.getLibraryBook()).isSameAs(libraryBook);
        assertThat(crawlerBook.getImportStatus()).isEqualTo(CrawlerBook.ImportStatus.IMPORTED);
        verify(versions, never()).save(any());
        verify(crawlerBooks, times(2)).linkLibraryBook(3L, user, libraryBook, CrawlerBook.ImportStatus.IMPORTED);
        verify(versions, times(1)).findByBookUserAndSourceTypeAndSourceIdOrderByIdDesc(user, "CRAWLER", "3");
    }

    @Test
    void refusesToReportTrashedBookAsSuccessfulImport() {
        User user = User.builder().id(1L).username("owner").build();
        CrawlerBook crawlerBook = book(user);
        Book trashedBook = Book.builder().id(20L).user(user)
                .deletedAt(java.time.LocalDateTime.now()).build();
        crawlerBook.setLibraryBook(trashedBook);
        CrawlerBookRepository crawlerBooks = mock(CrawlerBookRepository.class);
        CrawlerChapterRepository chapters = mock(CrawlerChapterRepository.class);
        BookRepository books = mock(BookRepository.class);
        CrawlerExportService service = new CrawlerExportService(mock(CrawlerManagementService.class), chapters,
                mock(CrawlerBookExportRepository.class), crawlerBooks, books,
                mock(com.aibook.repository.BookListRepository.class), mock(LibraryChapterRepository.class),
                mock(CategoryRepository.class), mock(TagRepository.class), mock(BookVersionRepository.class),
                mock(VersionReadingProgressRepository.class), mock(OperationLogService.class));
        when(crawlerBooks.findForLibraryImport(3L, user)).thenReturn(Optional.of(crawlerBook));
        when(chapters.findByCrawlerBookOrderByChapterIndexAsc(crawlerBook)).thenReturn(List.of(
                CrawlerChapter.builder().content("正文").build()));

        assertThatThrownBy(() -> service.importLibrary(user, 3L, List.of("STRUCTURED")))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("回收站");
        verifyNoInteractions(books);
        verify(crawlerBooks, never()).linkLibraryBook(any(), any(), any(), any());
    }

    @Test
    void refusesBookTitleCategoryAndPreservesManualLibraryClassification() {
        User user = User.builder().id(1L).build();
        CrawlerBook crawlerBook = book(user);
        crawlerBook.setCategory("《部分采集书》");
        Book libraryBook = Book.builder().user(user)
                .category(Category.builder().name("部分采集书").build()).build();
        CrawlerExportService service = service(mock(CrawlerManagementService.class),
                mock(CrawlerChapterRepository.class), mock(CrawlerBookExportRepository.class));

        ReflectionTestUtils.invokeMethod(service, "applyLibraryMetadata", libraryBook, crawlerBook, user);
        assertThat(libraryBook.getCategory()).isNull();
        libraryBook.setCategory(Category.builder().name("文学").build());
        ReflectionTestUtils.invokeMethod(service, "applyLibraryMetadata", libraryBook, crawlerBook, user);
        assertThat(libraryBook.getCategory().getName()).isEqualTo("文学");
        verifyNoInteractions((CategoryRepository) ReflectionTestUtils.getField(service, "categoryRepository"));
    }

    @Test
    void editsCompletedChapterWhileOtherChaptersAreStillBeingCollected() {
        User user = User.builder().id(1L).build();
        CrawlerBook book = book(user);
        CrawlerChapter chapter = CrawlerChapter.builder().id(9L).crawlerBook(book)
                .crawlStatus(CrawlerChapter.CrawlStatus.COMPLETED).content("旧正文").build();
        CrawlerManagementService management = mock(CrawlerManagementService.class);
        CrawlerChapterRepository chapters = mock(CrawlerChapterRepository.class);
        when(management.ownedBook(user, 3L)).thenReturn(book);
        when(management.hasActiveTask(book)).thenReturn(true);
        when(chapters.findForContentEdit(9L, 3L)).thenReturn(Optional.of(chapter));
        CrawlerExportService service = service(management, chapters, mock(CrawlerBookExportRepository.class));

        assertThat(service.saveEditedChapterContent(user, 3L, 9L, "修订\n正文", false)).isFalse();

        assertThat(chapter.getContent()).isEqualTo("修订\n正文");
        assertThat(chapter.getWordCount()).isEqualTo(4);
        assertThat(chapter.getContentHash()).hasSize(64);
        assertThat(chapter.getCrawlStatus()).isEqualTo(CrawlerChapter.CrawlStatus.COMPLETED);
        verify(chapters).save(chapter);
    }

    @Test
    void rejectsEditingCurrentlyCollectingChapterEvenIfTaskStateIsStale() {
        assertChapterEditBlocked(CrawlerChapter.CrawlStatus.CRAWLING, false);
    }

    @Test
    void rejectsEditingWaitingChapterWhileBookHasActiveTask() {
        assertChapterEditBlocked(CrawlerChapter.CrawlStatus.WAITING, true);
    }

    private void assertChapterEditBlocked(CrawlerChapter.CrawlStatus status, boolean active) {
        User user = User.builder().id(1L).build();
        CrawlerBook book = book(user);
        CrawlerChapter chapter = CrawlerChapter.builder().id(9L).crawlerBook(book)
                .crawlStatus(status).content("原正文").build();
        CrawlerManagementService management = mock(CrawlerManagementService.class);
        CrawlerChapterRepository chapters = mock(CrawlerChapterRepository.class);
        when(management.ownedBook(user, 3L)).thenReturn(book);
        when(management.hasActiveTask(book)).thenReturn(active);
        when(chapters.findForContentEdit(9L, 3L)).thenReturn(Optional.of(chapter));
        CrawlerExportService service = service(management, chapters, mock(CrawlerBookExportRepository.class));

        assertThatThrownBy(() -> service.saveEditedChapterContent(user, 3L, 9L, "修改", false))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("采集完成后编辑");
        assertThat(chapter.getContent()).isEqualTo("原正文");
        verify(chapters, never()).save(any());
    }

    @Test
    void chapterFromAnotherBookCannotBeEdited() {
        User user = User.builder().id(1L).build();
        CrawlerBook book = book(user);
        CrawlerManagementService management = mock(CrawlerManagementService.class);
        CrawlerChapterRepository chapters = mock(CrawlerChapterRepository.class);
        when(management.ownedBook(user, 3L)).thenReturn(book);
        when(chapters.findForContentEdit(9L, 3L)).thenReturn(Optional.empty());
        CrawlerExportService service = service(management, chapters, mock(CrawlerBookExportRepository.class));

        assertThatThrownBy(() -> service.saveEditedChapterContent(user, 3L, 9L, "修改", false))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("采集章节不存在");
        verify(chapters, never()).save(any());
    }

    private CrawlerExportService service(CrawlerManagementService management,
            CrawlerChapterRepository chapters, CrawlerBookExportRepository exports) {
        CrawlerExportService service = new CrawlerExportService(management, chapters, exports,
                mock(CrawlerBookRepository.class), mock(BookRepository.class),
                mock(com.aibook.repository.BookListRepository.class),
                mock(LibraryChapterRepository.class), mock(CategoryRepository.class),
                mock(TagRepository.class), mock(BookVersionRepository.class),
                mock(VersionReadingProgressRepository.class),
                mock(OperationLogService.class));
        ReflectionTestUtils.setField(service, "storagePath", temporaryDirectory.toString());
        ReflectionTestUtils.setField(service, "uploadPath", temporaryDirectory.resolve("uploads").toString());
        return service;
    }

    private CrawlerBook book(User user) {
        CrawlerSite site = CrawlerSite.builder().id(2L).user(user).siteName("示例站").siteCode("demo").build();
        return CrawlerBook.builder().id(3L).site(site).bookName("部分采集书")
                .chapterCount(2).crawledChapterCount(1).failedChapterCount(1)
                .crawlStatus(CrawlerBook.CrawlStatus.PARTIAL_SUCCESS).build();
    }
}
