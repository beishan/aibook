-- Run against aibook after preparing PostgreSQL 16 with pgvector.
-- Execute as the application database owner with permission to enable vector.
BEGIN;
CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE IF NOT EXISTS book_search_embeddings (
    book_id bigint NOT NULL REFERENCES books(id) ON DELETE CASCADE,
    index_version varchar(80) NOT NULL,
    source_hash varchar(32) NOT NULL,
    embedding vector(1024) NOT NULL,
    indexed_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (book_id, index_version)
);

CREATE OR REPLACE VIEW book_search_embedding_sources AS
SELECT source.id AS book_id, source.input, md5(source.input) AS source_hash
FROM (
    SELECT b.id,
           concat_ws(E'\n',
               '书名：' || left(b.title, 255),
               '作者：' || left(b.author, 255),
               '简介：' || left(b.description, 2400),
               '分类：' || left(c.name, 128),
               '标签：' || left(tag_names.names, 512)
           ) AS input
    FROM books b
    LEFT JOIN categories c ON c.id = b.category_id
    LEFT JOIN LATERAL (
        SELECT string_agg(t.name, '、' ORDER BY t.name, t.id) AS names
        FROM book_tags bt JOIN tags t ON t.id = bt.tag_id
        WHERE bt.book_id = b.id
    ) tag_names ON true
    WHERE b.deleted_at IS NULL AND b.format IS NOT NULL
      AND (
          NOT EXISTS (SELECT 1 FROM book_scan_sources bs WHERE bs.book_id = b.id)
          OR EXISTS (
              SELECT 1
              FROM book_scan_sources bs JOIN scan_directories sd ON sd.id = bs.scan_directory_id
              WHERE bs.book_id = b.id AND sd.library_visible IS DISTINCT FROM false
          )
      )
) source;
COMMIT;
