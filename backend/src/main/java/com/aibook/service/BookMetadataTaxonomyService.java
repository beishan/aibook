package com.aibook.service;

import com.aibook.model.entity.Book;
import com.aibook.model.entity.User;
import com.aibook.repository.CategoryRepository;
import com.aibook.repository.CrawlerBookRepository;
import com.aibook.repository.TagRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BookMetadataTaxonomyService {
    private static final int MAX_CANDIDATES = 24;
    private static final int MAX_OPTION_NAME_CHARS = 300;
    private final BookService books;
    private final CategoryRepository categories;
    private final TagRepository tags;
    private final CrawlerBookRepository crawlerBooks;

    record Option(long id, String name) {}

    record CrawlerEvidence(String siteName, String title, String author, String description) {}

    record Context(Book book, Option currentCategory, List<Option> currentTags,
                   List<Option> categoryOptions, List<Option> tagOptions, CrawlerEvidence crawlerEvidence) {
        Context(Book book, Option currentCategory, List<Option> currentTags,
                List<Option> categoryOptions, List<Option> tagOptions) {
            this(book, currentCategory, currentTags, categoryOptions, tagOptions, null);
        }
    }

    @Transactional(readOnly = true)
    public Context context(Long id, User user) {
        Book book = books.getBookEntity(id, user);
        Option currentCategory = book.getCategory() == null ? null
                : new Option(book.getCategory().getId(), book.getCategory().getName());
        var currentTags = book.getTags().stream()
                .map(tag -> new Option(tag.getId(), tag.getName()))
                .sorted(Comparator.comparingLong(Option::id))
                .toList();
        CrawlerEvidence crawler = crawlerEvidence(book, user);
        String description = descriptionForModel(book, crawler);
        String source = (book.getTitle() + " " + BookMetadataAiService.excerpt(description))
                .toLowerCase(Locale.ROOT);
        var categoryOptions = select(categories.findByUserOrderBySortOrderAscNameAsc(user).stream()
                .map(category -> new Option(category.getId(), category.getName()))
                .toList(), source);
        var tagOptions = select(tags.findByUserOrderByNameAsc(user).stream()
                .filter(tag -> !tag.isPending())
                .map(tag -> new Option(tag.getId(), tag.getName()))
                .toList(), source);
        return new Context(book, currentCategory, currentTags, categoryOptions, tagOptions, crawler);
    }

    private CrawlerEvidence crawlerEvidence(Book book, User user) {
        if (Book.SourceType.CRAWLER != book.getSourceType()) {
            return null;
        }
        var matches = crawlerBooks.findTop2ByLibraryBookAndSiteUserOrderByIdAsc(book, user);
        if (matches.size() != 1) {
            return null;
        }
        var source = matches.getFirst();
        return new CrawlerEvidence(source.getSite().getSiteName(), plain(source.getBookName(), 255),
                plain(source.getAuthor(), 255), plain(source.getDescription(), 2400));
    }

    static String descriptionForModel(Book book, CrawlerEvidence crawler) {
        String description = book.getDescription();
        return (description == null || description.isBlank()) && crawler != null
                ? crawler.description() : description;
    }

    private static String plain(String value, int limit) {
        if (value == null || value.isBlank() || value.length() > 16_000) {
            return null;
        }
        String text = Jsoup.parse(value).text().strip();
        return text.isEmpty() || text.length() > limit ? null : text;
    }

    private static List<Option> select(List<Option> options, String source) {
        var ranked = options.stream()
                .filter(option -> !option.name().isBlank() && option.name().length() <= 80)
                .sorted(Comparator.comparing(option -> !source.contains(option.name().toLowerCase(Locale.ROOT))))
                .toList();
        var chosen = new ArrayList<Option>();
        int remaining = MAX_OPTION_NAME_CHARS;
        for (Option option : ranked) {
            if (option.name().length() <= remaining) {
                chosen.add(option);
                remaining -= option.name().length();
                if (chosen.size() == MAX_CANDIDATES || remaining == 0) {
                    break;
                }
            }
        }
        return List.copyOf(chosen);
    }
}
