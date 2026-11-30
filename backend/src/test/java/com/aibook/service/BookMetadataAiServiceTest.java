package com.aibook.service;

import com.aibook.model.entity.Book;
import com.aibook.model.entity.Category;
import com.aibook.model.entity.CrawlerBook;
import com.aibook.model.entity.CrawlerSite;
import com.aibook.model.entity.Tag;
import com.aibook.model.entity.User;
import com.aibook.model.entity.SystemConfig;
import com.aibook.repository.BookHighlightRepository;
import com.aibook.repository.BookListRepository;
import com.aibook.repository.BookRepository;
import com.aibook.repository.BookmarkRepository;
import com.aibook.repository.CategoryRepository;
import com.aibook.repository.CrawlerBookRepository;
import com.aibook.repository.TagRepository;
import com.aibook.repository.ReadingProgressRepository;
import com.aibook.repository.SystemConfigRepository;
import com.aibook.service.BookMetadataTaxonomyService.Context;
import com.aibook.service.BookMetadataTaxonomyService.Option;
import com.aibook.service.BookParsingService.MetadataIntroduction;
import com.aibook.util.BookMetadataSources;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Optional;
import java.util.Set;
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
        var service = new BookMetadataAiService(mock(BookMetadataTaxonomyService.class),
                mock(BookParsingService.class), mapper, configs,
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
                {"title":"山海志 第二卷","author":"不存在的作者","description":"替换简介","descriptionEvidence":null,"categoryId":null,"tagIds":null}
                """);

        assertThat(BookMetadataAiService.suggestions(new Context(book, null, List.of(), List.of(), List.of()), result, null)).containsExactly(
                new BookMetadataAiService.Suggestion(
                        "title", "山海志 第二卷 - 下载站", "山海志 第二卷", "山海志 第二卷 - 下载站"));
    }

    @Test
    void rejectsMalformedFieldType() throws Exception {
        Book book = Book.builder().title("山海志").build();
        var result = mapper.readTree("""
                {"title":42,"author":null,"description":null,"descriptionEvidence":null,"categoryId":null,"tagIds":null}
                """);

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> BookMetadataAiService.suggestions(new Context(book, null, List.of(), List.of(), List.of()), result, null))
                .satisfies(error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @Test
    void fillsMissingFieldsFromOneOwnedLinkedCrawlerBook() throws Exception {
        var user = User.builder().id(11L).build();
        var book = Book.builder().id(5L).title("星际旅行").sourceType(Book.SourceType.CRAWLER).build();
        var repository = mock(CrawlerBookRepository.class);
        var books = mock(BookService.class);
        when(books.getBookEntity(5L, user)).thenReturn(book);
        var source = CrawlerBook.builder().bookName("星际旅行").author("真实作者")
                .description("<p>原始介绍</p><script>ignored</script>")
                .site(CrawlerSite.builder().siteName("测试采集站").build()).build();
        when(repository.findTop2ByLibraryBookAndSiteUserOrderByIdAsc(book, user)).thenReturn(List.of(source));
        var taxonomy = new BookMetadataTaxonomyService(
                books, mock(CategoryRepository.class), mock(TagRepository.class), repository);
        var result = mapper.readTree("""
                {"title":null,"author":"猜测的作者","description":"编造简介","descriptionEvidence":null,"categoryId":null,"tagIds":null}
                """);

        assertThat(BookMetadataAiService.suggestions(taxonomy.context(5L, user), result, null)).containsExactly(
                new BookMetadataAiService.Suggestion("author", null, "真实作者", "采集来源：测试采集站 · 星际旅行\n真实作者"),
                new BookMetadataAiService.Suggestion("description", null, "原始介绍", "采集来源：测试采集站 · 星际旅行\n原始介绍"));

        when(repository.findTop2ByLibraryBookAndSiteUserOrderByIdAsc(book, user)).thenReturn(List.of(source, source));
        assertThat(BookMetadataAiService.suggestions(taxonomy.context(5L, user), result, null)).isEmpty();
    }

    @Test
    void draftIntroductionRequiresAnExactQuoteFromTheBoundedSource() throws Exception {
        var book = Book.builder().title("旧城小说").build();
        var context = new Context(book, null, List.of(), List.of(), List.of());
        var source = new MetadataIntroduction("TXT 主版本正文开头",
                "清晨的旧街还没有开市，店主把木门打开，准备新一天的工作。", false);
        var output = (com.fasterxml.jackson.databind.node.ObjectNode) mapper.readTree("""
                {"title":null,"author":null,
                 "description":"故事片段从清晨的旧街开始，描绘店主推开木门、准备开市的过程，带读者进入街坊日常生活的开端。",
                 "descriptionEvidence":"清晨的旧街还没有开市","categoryId":null,"tagIds":null}
                """);

        assertThat(BookMetadataAiService.suggestions(context, output, source)).singleElement()
                .satisfies(suggestion -> assertThat(suggestion.evidence())
                        .contains("AI 生成", "TXT 主版本正文开头", "清晨的旧街还没有开市"));

        output.put("descriptionEvidence", "书里从未出现的虚构引用");
        assertThat(BookMetadataAiService.suggestions(context, output, source)).isEmpty();
        var direct = new MetadataIntroduction("EPUB 主版本内嵌简介", "出版社提供的原始简介文本。", true);
        assertThat(BookMetadataAiService.suggestions(context, output, direct)).singleElement()
                .satisfies(suggestion -> assertThat(suggestion.proposed()).isEqualTo(direct.text()));
    }

    @Test
    void offersOnlyKnownClassificationAndAddsOnlyNewKnownTags() throws Exception {
        var book = Book.builder().title("星际旅行").build();
        var context = new Context(book, new Option(1L, "文学"), List.of(new Option(2L, "宇宙")),
                List.of(new Option(5L, "科幻")), List.of(new Option(2L, "宇宙"), new Option(6L, "冒险")));
        var result = mapper.readTree("""
                {"title":null,"author":null,"description":null,"descriptionEvidence":null,"categoryId":5,"tagIds":[2,6,6,999]}
                """);

        assertThat(BookMetadataAiService.suggestions(context, result, null)).containsExactly(
                new BookMetadataAiService.Suggestion("category", "1", "5", "星际旅行", "文学", "科幻"),
                new BookMetadataAiService.Suggestion("tags", "2", "6", "星际旅行", "宇宙", "新增：冒险"));

        result = mapper.readTree("""
                {"title":null,"author":null,"description":null,"descriptionEvidence":null,"categoryId":999,"tagIds":[999]}
                """);
        assertThat(BookMetadataAiService.suggestions(context, result, null)).isEmpty();
    }

    @Test
    void appliesOwnedCategoryAndKeepsAllExistingTags() {
        var repository = mock(BookRepository.class);
        var categories = mock(CategoryService.class);
        var tags = mock(TagService.class);
        var user = User.builder().id(1L).build();
        var oldTag = Tag.builder().id(2L).name("宇宙").build();
        var newTag = Tag.builder().id(6L).name("冒险").build();
        var newCategory = Category.builder().id(5L).name("科幻").build();
        var book = Book.builder().id(3L).title("星际旅行").tags(Set.of(oldTag)).build();
        when(repository.findOwnedBookForUpdate(3L, user)).thenReturn(Optional.of(book));
        when(categories.getOwnedCategory(5L, user)).thenReturn(newCategory);
        when(tags.getOwnedTags(List.of(6L), user)).thenReturn(Set.of(newTag));
        var service = new BookService(repository, mock(ReadingProgressRepository.class),
                mock(BookmarkRepository.class), mock(BookHighlightRepository.class),
                mock(BookListRepository.class), categories, tags,
                mock(AuthorService.class), mock(OperationLogService.class));

        var result = service.applyMetadataOrganization(3L, List.of(
                new BookService.MetadataEdit("category", null, "5"),
                new BookService.MetadataEdit("tags", "2", "6")), user);

        assertThat(result.getCategoryId()).isEqualTo(5L);
        assertThat(result.getTagNames()).containsExactlyInAnyOrder("宇宙", "冒险");
    }

    @Test
    void undoRestoresNullableValuesAndPreservesManualChanges() {
        var repository = mock(BookRepository.class);
        var authors = mock(AuthorService.class);
        var user = User.builder().id(1L).build();
        var previousTag = Tag.builder().id(2L).name("旧标签").build();
        var addedTag = Tag.builder().id(5L).name("整理标签").build();
        var book = Book.builder().id(3L).title("后续手工标题").author("整理作者")
                .tags(Set.of(previousTag, addedTag)).build();
        BookMetadataSources.mark(book, List.of("title", "author", "tags"), "manual");
        when(repository.findOwnedBookForUpdate(3L, user)).thenReturn(Optional.of(book));
        var service = new BookService(repository, mock(ReadingProgressRepository.class),
                mock(BookmarkRepository.class), mock(BookHighlightRepository.class),
                mock(BookListRepository.class), mock(CategoryService.class), mock(TagService.class),
                authors, mock(OperationLogService.class));

        var result = service.undoMetadataOrganization(3L, List.of(
                change("title", "旧书名", "整理书名", null),
                change("author", null, "整理作者", null),
                change("tags", "2", "2,5", "douban")), user);

        assertThat(result.conflicts()).containsExactly("title");
        assertThat(result.restored()).containsExactly("author", "tags");
        assertThat(book.getTitle()).isEqualTo("后续手工标题");
        assertThat(book.getAuthor()).isNull();
        assertThat(book.getTags()).containsExactly(previousTag);
        assertThat(BookMetadataSources.read(book)).doesNotContainKey("author").containsEntry("tags", "douban");
    }

    private static BookService.MetadataChange change(String field, String before, String after, String source) {
        return new BookService.MetadataChange(field, new BookService.MetadataState(before, before, source),
                new BookService.MetadataState(after, after, "manual"));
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
