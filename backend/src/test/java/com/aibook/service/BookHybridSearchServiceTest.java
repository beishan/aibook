package com.aibook.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.aibook.model.entity.Book;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.client.RestClientException;

class BookHybridSearchServiceTest {
    @Test
    void exactMatchesStayFirstAndSharedCandidatesRankAheadOfSingleMatches() {
        assertThat(BookHybridSearchService.fuse(
                List.of(7L, 3L), List.of(1L, 4L, 3L), List.of(2L, 4L, 7L)))
                .containsExactly(7L, 3L, 4L, 1L, 2L);
    }

    @Test
    void queryEmbeddingFailureReturnsKeywordFallbackWithoutVectorQuery() {
        var books = mock(BookService.class);
        var embeddings = mock(BookEmbeddingClient.class);
        var jdbc = mock(JdbcTemplate.class);
        Specification<Book> eligible = (root, query, builder) -> builder.conjunction();
        Specification<Book> lexical = (root, query, builder) -> builder.conjunction();
        when(books.findLibraryBookIds(eq(eligible), anyInt(), eq(Sort.unsorted()))).thenReturn(List.of(1L));
        when(embeddings.embed(any())).thenThrow(new RestClientException("offline"));
        var search = new BookHybridSearchService(books, mock(BookEmbeddingIndexService.class), embeddings, jdbc);

        assertThat(search.search("晚清小说", eligible, lexical, PageRequest.of(0, 10))).isEmpty();
        verifyNoInteractions(jdbc);
    }
}
