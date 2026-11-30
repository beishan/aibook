package com.aibook.service;

import com.aibook.model.entity.Book;
import com.aibook.model.entity.User;
import com.aibook.repository.CategoryRepository;
import com.aibook.repository.TagRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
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

    record Option(long id, String name) {}

    record Context(Book book, Option currentCategory, List<Option> currentTags,
                   List<Option> categoryOptions, List<Option> tagOptions) {}

    @Transactional(readOnly = true)
    public Context context(Long id, User user) {
        Book book = books.getBookEntity(id, user);
        Option currentCategory = book.getCategory() == null ? null
                : new Option(book.getCategory().getId(), book.getCategory().getName());
        var currentTags = book.getTags().stream()
                .map(tag -> new Option(tag.getId(), tag.getName()))
                .sorted(Comparator.comparingLong(Option::id))
                .toList();
        String source = (book.getTitle() + " " + BookMetadataAiService.excerpt(book.getDescription()))
                .toLowerCase(Locale.ROOT);
        var categoryOptions = select(categories.findByUserOrderBySortOrderAscNameAsc(user).stream()
                .map(category -> new Option(category.getId(), category.getName()))
                .toList(), source);
        var tagOptions = select(tags.findByUserOrderByNameAsc(user).stream()
                .filter(tag -> !tag.isPending())
                .map(tag -> new Option(tag.getId(), tag.getName()))
                .toList(), source);
        return new Context(book, currentCategory, currentTags, categoryOptions, tagOptions);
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
