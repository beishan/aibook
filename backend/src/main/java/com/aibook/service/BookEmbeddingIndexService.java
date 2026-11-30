package com.aibook.service;

import jakarta.annotation.PreDestroy;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class BookEmbeddingIndexService {
    private static final int BATCH_SIZE = 8;
    private static final String BATCH_SQL = """
            SELECT s.book_id, s.input, s.source_hash
            FROM book_search_embedding_sources s
            LEFT JOIN book_search_embeddings e
                ON e.book_id = s.book_id AND e.index_version = ?
            WHERE s.book_id > ? AND (e.book_id IS NULL OR e.source_hash <> s.source_hash)
            ORDER BY s.book_id
            LIMIT ?
            """;
    private static final String STORE_SQL = """
            INSERT INTO book_search_embeddings (book_id, index_version, source_hash, embedding)
            SELECT s.book_id, ?, s.source_hash, CAST(? AS vector)
            FROM book_search_embedding_sources s
            WHERE s.book_id = ? AND s.source_hash = ?
            ON CONFLICT (book_id, index_version) DO UPDATE
                SET source_hash = EXCLUDED.source_hash, embedding = EXCLUDED.embedding, indexed_at = now()
            WHERE book_search_embeddings.source_hash <> EXCLUDED.source_hash
            """;

    private final JdbcTemplate jdbc;
    private final BookEmbeddingClient embeddings;
    private final boolean enabled;
    private final AtomicBoolean running = new AtomicBoolean();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private long cursor;
    private volatile String lastError;

    public BookEmbeddingIndexService(JdbcTemplate jdbc, BookEmbeddingClient embeddings,
                                     @Value("${aibook.semantic-index.enabled:false}") boolean enabled) {
        this.jdbc = jdbc;
        this.embeddings = embeddings;
        this.enabled = enabled;
    }

    private record Source(long id, String input, String hash) {}

    public record Status(boolean enabled, boolean schemaReady, boolean embedConfigured,
                         boolean running, Long total, Long indexed, String lastError) {}

    public Status status() {
        boolean schema = schemaReady();
        if (!schema) {
            return new Status(enabled, false, embeddings.configured(), running.get(), null, null, lastError);
        }
        Long total = jdbc.queryForObject("SELECT count(*) FROM book_search_embedding_sources", Long.class);
        Long indexed = jdbc.queryForObject("""
                SELECT count(*)
                FROM book_search_embedding_sources s
                JOIN book_search_embeddings e
                    ON e.book_id = s.book_id AND e.source_hash = s.source_hash
                WHERE e.index_version = ?
                """, Long.class, BookEmbeddingClient.INDEX_VERSION);
        return new Status(enabled, true, embeddings.configured(), running.get(), total, indexed, lastError);
    }

    boolean searchAvailable() {
        return enabled && embeddings.configured() && schemaReady();
    }

    private boolean schemaReady() {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT to_regclass('book_search_embeddings') IS NOT NULL
                    AND to_regclass('book_search_embedding_sources') IS NOT NULL
                """, Boolean.class));
    }

    @Scheduled(fixedDelay = 15000, initialDelay = 15000)
    void schedule() {
        if (enabled && embeddings.configured() && running.compareAndSet(false, true)) {
            worker.execute(this::indexBatch);
        }
    }

    private void indexBatch() {
        try {
            if (!schemaReady()) {
                lastError = "尚未准备语义索引数据库结构";
                return;
            }
            var sources = jdbc.query(BATCH_SQL,
                    (row, number) -> new Source(row.getLong("book_id"), row.getString("input"),
                            row.getString("source_hash")),
                    BookEmbeddingClient.INDEX_VERSION, cursor, BATCH_SIZE);
            if (sources.isEmpty()) {
                cursor = 0;
                lastError = null;
                return;
            }
            cursor = sources.getLast().id();
            var vectors = embeddings.embed(sources.stream().map(Source::input).toList());
            for (int i = 0; i < sources.size(); i++) {
                Source source = sources.get(i);
                jdbc.update(STORE_SQL, BookEmbeddingClient.INDEX_VERSION, vectors.get(i), source.id(), source.hash());
            }
            lastError = null;
        } catch (RuntimeException ex) {
            lastError = "生成或保存书籍向量失败，请检查模型和数据库";
            log.warn("Unable to prepare book embeddings: {}", ex.getClass().getSimpleName());
        } finally {
            running.set(false);
        }
    }

    @PreDestroy
    void close() {
        worker.shutdownNow();
    }
}
