package com.aibook.service;

import com.aibook.dto.BookDTO;
import com.aibook.model.entity.Book;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

@Service
@RequiredArgsConstructor
@Slf4j
public class BookHybridSearchService {
    private static final int CANDIDATES = 100;
    private static final int ELIGIBLE_LIMIT = 50_000;
    private static final int QUERY_LIMIT = 400;
    private static final int RRF_OFFSET = 60;
    private static final String QUERY_INSTRUCTION =
            "Instruct: Given a search query, retrieve books whose metadata is relevant to the query\nQuery:";
    private static final String SEMANTIC_SQL = """
            SELECT e.book_id
            FROM book_search_embeddings e
            JOIN book_search_embedding_sources s
                ON s.book_id = e.book_id AND s.source_hash = e.source_hash
            WHERE e.index_version = ? AND e.book_id = ANY (?)
            ORDER BY e.embedding <=> CAST(? AS vector), e.book_id
            LIMIT ?
            """;

    private final BookService books;
    private final BookEmbeddingIndexService index;
    private final BookEmbeddingClient embeddings;
    private final JdbcTemplate jdbc;
    private final Cache<String, String> queryVectors = Caffeine.newBuilder()
            .maximumSize(256).expireAfterWrite(Duration.ofMinutes(5)).build();

    public boolean available() {
        try {
            return index.searchAvailable();
        } catch (DataAccessException ex) {
            return false;
        }
    }

    public Optional<Page<BookDTO>> search(String keyword, Specification<Book> eligible,
                                          Specification<Book> lexical, Pageable page) {
        String query = keyword.strip();
        if (query.length() > QUERY_LIMIT) {
            return Optional.empty();
        }

        List<Long> semantic;
        try {
            List<Long> eligibleIds = books.findLibraryBookIds(eligible, ELIGIBLE_LIMIT + 1, Sort.unsorted());
            if (eligibleIds.size() > ELIGIBLE_LIMIT || eligibleIds.isEmpty()) {
                return Optional.empty();
            }
            String vector = queryVectors.get(query, term ->
                    embeddings.embed(List.of(QUERY_INSTRUCTION + " " + term)).getFirst());
            semantic = semanticIds(eligibleIds, vector);
            if (semantic.isEmpty()) {
                return Optional.empty();
            }
        } catch (DataAccessException | RestClientException | IllegalArgumentException ex) {
            log.debug("Hybrid search fell back to keyword search: {}", ex.getClass().getSimpleName());
            return Optional.empty();
        }

        String exactQuery = query.toLowerCase(Locale.ROOT);
        Specification<Book> exact = eligible.and((root, criteria, cb) -> cb.or(
                cb.equal(cb.lower(cb.trim(root.get("title"))), exactQuery),
                cb.equal(cb.lower(cb.trim(root.get("author"))), exactQuery),
                cb.equal(cb.lower(cb.trim(root.get("isbn"))), exactQuery)));
        Sort stableSort = page.getSort().and(Sort.by("id"));
        List<Long> exactIds = books.findLibraryBookIds(exact, CANDIDATES, stableSort);
        List<Long> keywordIds = books.findLibraryBookIds(lexical, CANDIDATES, stableSort);
        List<Long> ranked = fuse(exactIds, keywordIds, semantic);
        int start = (int) Math.min(page.getOffset(), ranked.size());
        List<Long> pageIds = ranked.subList(start, Math.min(start + page.getPageSize(), ranked.size()));
        var byId = books.findLibraryBooksByIds(eligible, pageIds).stream()
                .collect(Collectors.toMap(BookDTO::getId, Function.identity()));
        List<BookDTO> results = pageIds.stream().filter(byId::containsKey).map(byId::get).toList();
        return Optional.of(new PageImpl<>(results, page, ranked.size()));
    }

    private List<Long> semanticIds(List<Long> eligible, String vector) {
        return jdbc.execute((ConnectionCallback<List<Long>>) connection -> {
            var ids = connection.createArrayOf("bigint", eligible.toArray(Long[]::new));
            try (var statement = connection.prepareStatement(SEMANTIC_SQL)) {
                statement.setQueryTimeout(5);
                statement.setString(1, BookEmbeddingClient.INDEX_VERSION);
                statement.setArray(2, ids);
                statement.setString(3, vector);
                statement.setInt(4, CANDIDATES);
                try (var rows = statement.executeQuery()) {
                    var results = new ArrayList<Long>();
                    while (rows.next()) {
                        results.add(rows.getLong(1));
                    }
                    return results;
                }
            } finally {
                ids.free();
            }
        });
    }

    static List<Long> fuse(List<Long> exact, List<Long> keyword, List<Long> semantic) {
        var ranked = new LinkedHashSet<>(exact);
        var scores = new HashMap<Long, Double>();
        for (List<Long> source : List.of(keyword, semantic)) {
            for (int i = 0; i < source.size(); i++) {
                scores.merge(source.get(i), 1.0 / (RRF_OFFSET + i + 1), Double::sum);
            }
        }
        scores.keySet().stream()
                .sorted(Comparator.<Long>comparingDouble(scores::get).reversed().thenComparingLong(id -> id))
                .forEachOrdered(ranked::add);
        return List.copyOf(ranked);
    }
}
