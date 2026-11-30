package com.aibook.service;

import com.aibook.model.entity.Book;
import com.aibook.repository.BookRepository;
import com.aibook.util.BookMetadataSources;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BookParsingServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldReparseTextChapters() throws Exception {
        Path file = tempDir.resolve("测试书籍.txt");
        Files.writeString(
                file,
                "第一章 开始\n正文\n第二章 继续\n正文",
                StandardCharsets.UTF_8);
        Book book = Book.builder()
                .title("测试书籍")
                .format("txt")
                .filePath(file.toString())
                .build();

        BookParsingService parsingService = service();
        BookParsingService.ParseResult result = parsingService.reparse(book);

        assertEquals(2, result.getChapterCount());
        assertEquals(2, result.getBook().getChapterCount());
        assertEquals(2, parsingService.getTableOfContents(book).size());
    }

    @Test
    void chapterPreviewReparsesTextWithoutChangingSavedDirectory() throws Exception {
        Path file = tempDir.resolve("preview.txt");
        Files.writeString(file, "第一章 开始\n正文\n第二章 继续\n正文", StandardCharsets.UTF_8);
        String existing = """
                [{"title":"旧目录","startIndex":0,"endIndex":5}]
                """;
        Book book = Book.builder().title("预览").format("txt").filePath(file.toString())
                .chapterInfo(existing).chapterCount(1).build();

        var preview = service().previewChapterDirectory(book);

        assertEquals(1, preview.previousItemCount());
        assertEquals(2, preview.readableChapterCount());
        assertEquals(Boolean.TRUE, preview.differsFromSaved());
        assertEquals("第一章 开始", preview.items().getFirst().getTitle());
        assertEquals(existing, book.getChapterInfo());
        assertEquals(1, book.getChapterCount());
    }

    @Test
    void extractsOnlyABoundedTextOpeningAndPreservesUtf8() throws Exception {
        Path file = tempDir.resolve("opening.txt");
        Files.writeString(file, ("前" + "清晨的旧街还没有开市。".repeat(3000) + "后半内容"), StandardCharsets.UTF_8);
        var book = Book.builder().format("txt").filePath(file.toString()).build();

        var sample = service().previewIntroduction(book);

        assertEquals("TXT 主版本正文开头", sample.source());
        assertEquals(1200, sample.text().codePointCount(0, sample.text().length()));
        assertTrue(sample.text().startsWith("前清晨的旧街还没有开市"));
        assertTrue(!sample.text().contains("后半内容"));
        assertNull(book.getDescription());
    }

    @Test
    void readsEpubEmbeddedDescriptionWithoutReparsingBookFields() throws Exception {
        Path file = tempDir.resolve("embedded-introduction.epub");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
            addEntry(zip, "META-INF/container.xml", """
                    <container><rootfiles><rootfile full-path="content.opf"/></rootfiles></container>
                    """);
            addEntry(zip, "content.opf", """
                    <package xmlns:dc="http://purl.org/dc/elements/1.1/">
                      <metadata><dc:description>这是一段来自电子书文件的原始简介。</dc:description></metadata>
                    </package>
                    """);
        }
        var book = Book.builder().title("书库书名").format("epub").filePath(file.toString()).build();

        var introduction = service().previewIntroduction(book);

        assertEquals("EPUB 主版本内嵌简介", introduction.source());
        assertEquals("这是一段来自电子书文件的原始简介。", introduction.text());
        assertTrue(introduction.directDescription());
        assertNull(book.getDescription());
        assertEquals("书库书名", book.getTitle());
    }

    @Test
    void shouldNotReplaceUploadedTitleWithUuidStorageFilename() throws Exception {
        Path file = tempDir.resolve("cfe3012c-dff6-4b6e-b3bc-4af90d3fcae3.txt");
        Files.writeString(file, "第一章 开始\n正文", StandardCharsets.UTF_8);
        Book book = Book.builder()
                .title("盗墓笔记")
                .format("txt")
                .filePath(file.toString())
                .build();

        BookParsingService.ParseResult result = service().reparse(book);

        assertEquals("盗墓笔记", result.getBook().getTitle());
        assertTrue(!result.getUpdatedFields().contains("title"));
    }

    @Test
    void shouldReparseEpubMetadataAndSpineCount() throws Exception {
        Path file = tempDir.resolve("sample.epub");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
            addEntry(zip, "META-INF/container.xml", """
                    <?xml version="1.0"?>
                    <container xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                      <rootfiles>
                        <rootfile full-path="OEBPS/content.opf"/>
                      </rootfiles>
                    </container>
                    """);
            addEntry(zip, "OEBPS/content.opf", """
                    <?xml version="1.0"?>
                    <package xmlns="http://www.idpf.org/2007/opf">
                      <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                        <dc:title>重新解析的书名</dc:title>
                        <dc:creator>测试作者</dc:creator>
                        <dc:language>zh-CN</dc:language>
                        <meta name="cover" content="cover-image"/>
                      </metadata>
                      <manifest>
                        <item id="cover-image" href="images/cover.png" media-type="image/png"/>
                        <item id="navigation" href="nav.xhtml"
                              media-type="application/xhtml+xml" properties="nav"/>
                        <item id="chapter1" href="text/chapter1.xhtml"
                              media-type="application/xhtml+xml"/>
                        <item id="chapter2" href="text/chapter2.xhtml"
                              media-type="application/xhtml+xml"/>
                        <item id="chapter3" href="text/chapter3.xhtml"
                              media-type="application/xhtml+xml"/>
                      </manifest>
                      <spine>
                        <itemref idref="chapter1"/>
                        <itemref idref="chapter2"/>
                        <itemref idref="chapter3"/>
                      </spine>
                    </package>
                    """);
            addEntry(zip, "OEBPS/nav.xhtml", """
                    <?xml version="1.0"?>
                    <html xmlns="http://www.w3.org/1999/xhtml"
                          xmlns:epub="http://www.idpf.org/2007/ops">
                      <body>
                        <nav epub:type="toc">
                          <ol>
                            <li><a href="text/chapter1.xhtml">第一章</a></li>
                            <li>
                              <a href="text/chapter2.xhtml">第二章</a>
                              <ol>
                                <li><a href="text/chapter3.xhtml">第二章附录</a></li>
                                <li><a href="text/chapter3.xhtml#notes">附录注释</a></li>
                              </ol>
                            </li>
                          </ol>
                        </nav>
                      </body>
                    </html>
                    """);
            zip.putNextEntry(new ZipEntry("OEBPS/images/cover.png"));
            zip.write(new byte[] {
                    (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 0
            });
            zip.closeEntry();
        }
        Book book = Book.builder()
                .title("旧书名")
                .format("epub")
                .filePath(file.toString())
                .build();

        BookParsingService parsingService = service();
        BookParsingService.ParseResult result = parsingService.reparse(book);

        assertEquals("重新解析的书名", result.getBook().getTitle());
        assertEquals("测试作者", result.getBook().getAuthor());
        assertEquals(3, result.getChapterCount());
        assertTrue(result.getBook().getCoverUrl().startsWith("covers/"));
        assertTrue(Files.exists(tempDir.resolve(result.getBook().getCoverUrl())));
        var toc = parsingService.getTableOfContents(book);
        assertEquals(4, toc.size());
        var directory = parsingService.previewChapterDirectory(book);
        assertEquals(3, directory.spineItemCount());
        assertEquals(4, directory.items().size());
        assertNull(directory.readableChapterCount());
        assertEquals("第一章", toc.get(0).getTitle());
        assertEquals("text/chapter3.xhtml", toc.get(2).getHref());
        assertEquals(1, toc.get(2).getDepth());
    }

    @Test
    void shouldExtractDescriptionFromEpubIntroductionChapter() throws Exception {
        Path file = tempDir.resolve("description-chapter.epub");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
            addEntry(zip, "META-INF/container.xml", """
                    <?xml version="1.0"?>
                    <container xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                      <rootfiles>
                        <rootfile full-path="OEBPS/content.opf"/>
                      </rootfiles>
                    </container>
                    """);
            addEntry(zip, "OEBPS/content.opf", """
                    <?xml version="1.0"?>
                    <package xmlns="http://www.idpf.org/2007/opf">
                      <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                        <dc:title>带简介章节的书</dc:title>
                      </metadata>
                      <manifest>
                        <item id="navigation" href="navigation/nav.xhtml"
                              media-type="application/xhtml+xml" properties="nav"/>
                        <item id="introduction" href="text/introduction.xhtml"
                              media-type="application/xhtml+xml"/>
                        <item id="chapter1" href="text/chapter1.xhtml"
                              media-type="application/xhtml+xml"/>
                      </manifest>
                      <spine>
                        <itemref idref="introduction"/>
                        <itemref idref="chapter1"/>
                      </spine>
                    </package>
                    """);
            addEntry(zip, "OEBPS/navigation/nav.xhtml", """
                    <?xml version="1.0"?>
                    <html xmlns="http://www.w3.org/1999/xhtml"
                          xmlns:epub="http://www.idpf.org/2007/ops">
                      <body>
                        <nav epub:type="toc">
                          <ol>
                            <li><a href="../text/introduction.xhtml">内容简介</a></li>
                            <li><a href="../text/chapter1.xhtml">第一章</a></li>
                          </ol>
                        </nav>
                      </body>
                    </html>
                    """);
            addEntry(zip, "OEBPS/text/introduction.xhtml", """
                    <?xml version="1.0"?>
                    <html xmlns="http://www.w3.org/1999/xhtml">
                      <head><title>内容简介</title></head>
                      <body>
                        <h1>内容简介</h1>
                        <p>这是从 EPUB 简介章节提取的第一段内容。</p>
                        <p>   </p>
                        <p>

                        </p>
                        <p>第二段内容会保留为独立段落。</p>
                      </body>
                    </html>
                    """);
            addEntry(zip, "OEBPS/text/chapter1.xhtml", """
                    <html xmlns="http://www.w3.org/1999/xhtml">
                      <body><p>正文内容</p></body>
                    </html>
                    """);
        }
        Book book = Book.builder()
                .title("旧书名")
                .format("epub")
                .filePath(file.toString())
                .build();

        BookParsingService.ParseResult result = service().reparse(book);

        assertEquals(
                "这是从 EPUB 简介章节提取的第一段内容。\n\n第二段内容会保留为独立段落。",
                result.getBook().getDescription());
        assertTrue(result.getUpdatedFields().contains("description"));
    }

    @Test
    void shouldPreferAndNormalizeEpubMetadataDescription() throws Exception {
        Path file = tempDir.resolve("metadata-description.epub");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
            addEntry(zip, "META-INF/container.xml", """
                    <?xml version="1.0"?>
                    <container xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                      <rootfiles>
                        <rootfile full-path="content.opf"/>
                      </rootfiles>
                    </container>
                    """);
            addEntry(zip, "content.opf", """
                    <?xml version="1.0"?>
                    <package xmlns="http://www.idpf.org/2007/opf">
                      <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                        <dc:description><![CDATA[
                          <p>来自元数据的<strong>内容简介</strong>，应优先使用。</p>
                          <p></p><p>   </p>
                          <p>多余的空段落会被忽略。</p>
                        ]]></dc:description>
                      </metadata>
                      <manifest/>
                      <spine/>
                    </package>
                    """);
        }
        Book book = Book.builder()
                .title("元数据简介测试")
                .format("epub")
                .filePath(file.toString())
                .build();

        BookParsingService.ParseResult result = service().reparse(book);

        assertEquals(
                "来自元数据的内容简介，应优先使用。\n\n多余的空段落会被忽略。",
                result.getBook().getDescription());
    }

    @Test
    void shouldReadNcxWithStandardDoctypeWithoutLoadingExternalDtd() throws Exception {
        Path file = tempDir.resolve("ncx-doctype.epub");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
            addEntry(zip, "META-INF/container.xml", """
                    <?xml version="1.0"?>
                    <container xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                      <rootfiles>
                        <rootfile full-path="OEBPS/content.opf"/>
                      </rootfiles>
                    </container>
                    """);
            addEntry(zip, "OEBPS/content.opf", """
                    <?xml version="1.0"?>
                    <package xmlns="http://www.idpf.org/2007/opf">
                      <metadata/>
                      <manifest>
                        <item id="toc" href="toc.ncx"
                              media-type="application/x-dtbncx+xml"/>
                        <item id="chapter1" href="chapter1.xhtml"
                              media-type="application/xhtml+xml"/>
                      </manifest>
                      <spine toc="toc">
                        <itemref idref="chapter1"/>
                      </spine>
                    </package>
                    """);
            addEntry(zip, "OEBPS/toc.ncx", """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <!DOCTYPE ncx PUBLIC "-//NISO//DTD ncx 2005-1//EN"
                      "http://www.daisy.org/z3986/2005/ncx-2005-1.dtd">
                    <ncx xmlns="http://www.daisy.org/z3986/2005/ncx/">
                      <navMap>
                        <navPoint id="chapter-1">
                          <navLabel><text>第一章 开始</text></navLabel>
                          <content src="chapter1.xhtml"/>
                        </navPoint>
                      </navMap>
                    </ncx>
                    """);
        }
        Book book = Book.builder()
                .title("带 NCX 目录的书籍")
                .format("epub")
                .filePath(file.toString())
                .build();

        var toc = service().getTableOfContents(book);

        assertEquals(1, toc.size());
        assertEquals("第一章 开始", toc.get(0).getTitle());
        assertEquals("chapter1.xhtml", toc.get(0).getHref());
    }

    @Test
    void shouldNotResolveExternalEntityDeclaredByEpubXml() throws Exception {
        Path secret = tempDir.resolve("secret.txt");
        Files.writeString(secret, "不应读取的外部内容", StandardCharsets.UTF_8);
        Path file = tempDir.resolve("external-entity.epub");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
            addEntry(zip, "META-INF/container.xml", """
                    <?xml version="1.0"?>
                    <container xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                      <rootfiles>
                        <rootfile full-path="content.opf"/>
                      </rootfiles>
                    </container>
                    """);
            addEntry(zip, "content.opf", """
                    <?xml version="1.0"?>
                    <package xmlns="http://www.idpf.org/2007/opf">
                      <metadata/>
                      <manifest>
                        <item id="toc" href="toc.ncx"
                              media-type="application/x-dtbncx+xml"/>
                        <item id="chapter1" href="chapter1.xhtml"
                              media-type="application/xhtml+xml"/>
                      </manifest>
                      <spine toc="toc"><itemref idref="chapter1"/></spine>
                    </package>
                    """);
            addEntry(zip, "toc.ncx", """
                    <?xml version="1.0"?>
                    <!DOCTYPE ncx [
                      <!ENTITY external SYSTEM "%s">
                    ]>
                    <ncx xmlns="http://www.daisy.org/z3986/2005/ncx/">
                      <navMap>
                        <navPoint id="chapter-1">
                          <navLabel><text>&external;</text></navLabel>
                          <content src="chapter1.xhtml"/>
                        </navPoint>
                      </navMap>
                    </ncx>
                    """.formatted(secret.toUri()));
        }
        Book book = Book.builder()
                .title("外部实体测试")
                .format("epub")
                .filePath(file.toString())
                .build();

        var toc = service().getTableOfContents(book);

        assertEquals(1, toc.size());
        assertEquals("第 1 章", toc.get(0).getTitle());
    }

    @Test
    void reparsesComicInfoAndPreservesManualFields() throws Exception {
        Path file = tempDir.resolve("volume.cbz");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
            addEntry(zip, "comicinfo.xml", """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <ComicInfo>
                      <Title>特别篇</Title>
                      <Writer>漫画作者</Writer>
                      <Summary><![CDATA[<p>漫画简介</p><script>hidden</script>]]></Summary>
                      <Series>  漫画   系列  </Series>
                      <Number>02.50</Number>
                      <Pages><Page><Title>附页</Title></Page></Pages>
                    </ComicInfo>
                    """);
        }
        Book book = Book.builder().title("volume").author("手工作者")
                .format("cbz").filePath(file.toString()).build();
        BookMetadataSources.mark(book, "title", "filename");
        BookMetadataSources.mark(book, "author", "manual");

        var result = service().reparse(book);

        assertEquals("特别篇", book.getTitle());
        assertEquals("手工作者", book.getAuthor());
        assertEquals("漫画简介", book.getDescription());
        assertEquals("漫画 系列", book.getSeriesName());
        assertEquals(new BigDecimal("2.5"), book.getSeriesIndex());
        assertEquals("embedded", BookMetadataSources.read(book).get("seriesIndex"));
        assertEquals(List.of("fileSize", "title", "description", "seriesName", "seriesIndex"),
                result.getUpdatedFields());
    }

    @Test
    void ignoresInvalidComicNumberAndDoesNotRestoreManuallyClearedSeries() throws Exception {
        Path file = tempDir.resolve("special.cbz");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
            addEntry(zip, "ComicInfo.xml", """
                    <ComicInfo><Series>新系列</Series><Number>2A</Number></ComicInfo>
                    """);
        }
        Book book = Book.builder().title("已入库的书名").seriesName("旧系列")
                .seriesIndex(BigDecimal.ONE).format("cbz").filePath(file.toString()).build();
        BookMetadataSources.mark(book, List.of("seriesName", "seriesIndex"), "embedded");

        var parsing = service();
        parsing.reparse(book);
        assertEquals("已入库的书名", book.getTitle());
        assertEquals("新系列", book.getSeriesName());
        assertNull(book.getSeriesIndex());

        book.setSeriesName(null);
        BookMetadataSources.mark(book, "seriesName", "manual");
        parsing.reparse(book);
        assertNull(book.getSeriesName());
    }

    @Test
    void ignoresOversizedAndUnsafeComicInfo() throws Exception {
        Path secret = Files.writeString(tempDir.resolve("secret.txt"), "private-data");
        var parsing = service();
        for (String xml : List.of(
                "<ComicInfo><Writer>" + "x".repeat(256 * 1024) + "</Writer></ComicInfo>",
                "<ComicInfo><Writer>" + "<x>".repeat(100) + "deep" + "</x>".repeat(100)
                        + "</Writer></ComicInfo>",
                """
                <!DOCTYPE ComicInfo [<!ENTITY local SYSTEM "%s">]>
                <ComicInfo><Writer>&local;</Writer><Series>不应导入</Series></ComicInfo>
                """.formatted(secret.toUri()))) {
            Path file = tempDir.resolve("unsafe.cbz");
            try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
                addEntry(zip, "ComicInfo.xml", xml);
            }
            Book book = Book.builder().title("原始书名").format("cbz").filePath(file.toString()).build();

            assertEquals(List.of("fileSize"), parsing.reparse(book).getUpdatedFields());
            assertNull(book.getAuthor());
            assertNull(book.getSeriesName());
        }
    }

    private BookParsingService service() {
        BookRepository repository = mock(BookRepository.class);
        when(repository.save(any(Book.class))).thenAnswer(invocation -> invocation.getArgument(0));
        BookCoverService coverService = new BookCoverService(repository);
        ReflectionTestUtils.setField(coverService, "uploadDir", tempDir.toString());
        ReflectionTestUtils.setField(coverService, "coverDir", "covers");
        return new BookParsingService(
                repository,
                new TxtParserService(),
                new ObjectMapper(),
                coverService,
                mock(AuthorService.class),
                new ComicArchiveService());
    }

    private void addEntry(ZipOutputStream zip, String name, String content) throws Exception {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
