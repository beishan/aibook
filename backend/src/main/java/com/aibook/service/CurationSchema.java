package com.aibook.service;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class CurationSchema implements ApplicationRunner {
    private final JdbcTemplate jdbc;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS curation_access (
                    owner_id bigint REFERENCES users ON DELETE CASCADE,
                    member_id bigint REFERENCES users ON DELETE CASCADE,
                    PRIMARY KEY(owner_id, member_id)
                )
                """);
        jdbc.execute("CREATE SEQUENCE IF NOT EXISTS curation_order");
        // No row is required for an untouched book. Queueing preserves the previous completion.
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS curation_state (
                    book_id bigint PRIMARY KEY REFERENCES books ON DELETE CASCADE,
                    position_id bigint,
                    finished_at timestamp,
                    finished_by varchar(255),
                    revision bigint NOT NULL DEFAULT 1
                )
                """);
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS curation_history (
                    id bigserial PRIMARY KEY,
                    book_id bigint NOT NULL REFERENCES books ON DELETE CASCADE,
                    actor_id bigint REFERENCES users ON DELETE SET NULL,
                    finished_at timestamp NOT NULL
                )
                """);
        jdbc.execute("""
                CREATE INDEX IF NOT EXISTS curation_history_date
                ON curation_history(finished_at, book_id)
                """);
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS curation_cursor (
                    actor_id bigint PRIMARY KEY REFERENCES users ON DELETE CASCADE,
                    position_id bigint,
                    layout varchar(8) DEFAULT 'list'
                )
                """);
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS curation_recent (
                    actor_id bigint REFERENCES users ON DELETE CASCADE,
                    kind varchar(10),
                    item_id bigint,
                    used_at timestamp NOT NULL,
                    PRIMARY KEY(actor_id, kind, item_id)
                )
                """);
    }
}
