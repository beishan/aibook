package com.aibook.service;

import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class CurationCatalog {
    private final NamedParameterJdbcTemplate db;

    public record Filter(Long owner, String keyword, String status, String format, String author,
                         Long category, Long tag, Boolean cover, Boolean description, String curator) {}

    public record Batch(Filter filter, List<Long> ids, Integer amount, boolean excludeDone,
                        boolean allMatching) {}

    static final String ACCESS = """
            (b.user_id = :actor OR EXISTS (
                SELECT 1 FROM curation_access a WHERE a.owner_id=b.user_id AND a.member_id=:actor))
            """;
    static final String BASE = """
            FROM books b JOIN users u ON u.id=b.user_id
            LEFT JOIN curation_state s ON s.book_id=b.id
            WHERE b.deleted_at IS NULL AND
            """ + ACCESS;
    static final String PENDING = " AND s.position_id IS NOT NULL";
    static final String DONE = " AND s.position_id IS NULL AND s.finished_at IS NOT NULL";
    static final String NEW = " AND s.position_id IS NULL AND s.finished_at IS NULL";

    static String where(Filter f, Map<String, Object> p) {
        StringBuilder sql = new StringBuilder(BASE);
        if (f == null) return sql.toString();
        if (f.owner != null) {
            sql.append(" AND b.user_id=:owner");
            p.put("owner", f.owner);
        }
        if (f.keyword != null && !f.keyword.isBlank()) {
            sql.append(" AND (strpos(lower(b.title), lower(:q))>0 OR strpos(lower(b.author), lower(:q))>0)");
            p.put("q", f.keyword.trim());
        }
        if (f.format != null && !f.format.isBlank()) {
            sql.append(" AND lower(b.format)=lower(:format)");
            p.put("format", f.format);
        }
        if (f.curator != null && !f.curator.isBlank()) {
            sql.append(" AND s.finished_by=:curator");
            p.put("curator", f.curator);
        }
        if (f.category != null) {
            sql.append(f.category == 0 ? " AND b.category_id IS NULL" : " AND b.category_id=:category");
            p.put("category", f.category);
        }
        if (f.tag != null) {
            sql.append(f.tag == 0
                    ? " AND NOT EXISTS (SELECT 1 FROM book_tags t WHERE t.book_id=b.id)"
                    : " AND EXISTS (SELECT 1 FROM book_tags t WHERE t.book_id=b.id AND t.tag_id=:tag)");
            p.put("tag", f.tag);
        }
        if (f.cover != null) {
            sql.append(" AND nullif(trim(b.cover_url),'') IS ").append(f.cover ? "NOT NULL" : "NULL");
        }
        if (f.description != null) {
            sql.append(" AND nullif(trim(b.description),'') IS ").append(f.description ? "NOT NULL" : "NULL");
        }
        if ("empty".equals(f.author)) sql.append(" AND nullif(trim(b.author),'') IS NULL");
        if ("unknown".equals(f.author)) {
            sql.append(" AND lower(trim(b.author)) IN ('未知作者','未知','佚名','unknown','unknown author')");
        }
        return sql + switch (Objects.toString(f.status, "")) {
            case "pending" -> PENDING;
            case "done" -> DONE;
            case "new" -> NEW;
            case "all", "" -> "";
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "整理状态无效");
        };
    }

    @Transactional(readOnly = true)
    public Map<String, Object> overview(long actor) {
        var p = Map.of("actor", actor);
        var result = new HashMap<>(db.queryForMap("""
                SELECT count(*) AS total,
                    count(s.position_id) AS pending,
                    count(*) FILTER (WHERE s.position_id IS NULL AND s.finished_at IS NOT NULL) AS done
                """ + BASE, p));
        result.putAll(db.queryForMap("""
                SELECT count(distinct h.book_id) AS week,
                    count(distinct h.book_id) FILTER (WHERE h.finished_at >= current_date) AS today
                FROM curation_history h JOIN books b ON h.book_id=b.id
                WHERE b.deleted_at IS NULL AND h.finished_at >= date_trunc('week', current_date) AND
                """ + ACCESS, p));
        result.put("owners", db.queryForList("""
                SELECT id, username AS name FROM users
                WHERE id=:actor OR id IN (SELECT owner_id FROM curation_access WHERE member_id=:actor)
                ORDER BY username
                """, p));
        result.put("members", db.queryForList("""
                SELECT id, username AS name FROM users
                WHERE id IN (SELECT member_id FROM curation_access WHERE owner_id=:actor)
                """, p));
        result.put("layout", db.queryForObject("""
                SELECT coalesce((SELECT layout FROM curation_cursor WHERE actor_id=:actor),'list')
                """, p, String.class));
        result.put("formats", db.queryForList("SELECT DISTINCT lower(b.format) " + BASE
                + " AND b.format IS NOT NULL ORDER BY 1", p, String.class));
        result.put("curators", db.queryForList("SELECT DISTINCT s.finished_by " + BASE
                + DONE + " ORDER BY 1", p, String.class));
        for (String kind : List.of("categories", "tags")) {
            String type = kind.equals("tags") ? "tag" : "category";
            String sql = """
                    SELECT b.id, b.user_id AS owner, b.name, u.username, r.used_at AS recent
                    FROM %s b JOIN users u ON u.id=b.user_id
                    LEFT JOIN curation_recent r ON r.actor_id=:actor AND r.kind='%s' AND r.item_id=b.id
                    WHERE
                    """.formatted(kind, type) + ACCESS;
            if (kind.equals("tags")) sql += " AND NOT coalesce(b.pending,false)";
            result.put(kind, db.queryForList(sql + " ORDER BY r.used_at DESC NULLS LAST,b.name", p));
        }
        return result;
    }

    public List<String> authors(long actor, long owner, String query) {
        return db.queryForList("""
                SELECT DISTINCT b.name FROM authors b WHERE b.user_id=:owner
                AND strpos(lower(b.name),lower(:q))>0 AND
                """ + ACCESS + " ORDER BY 1 LIMIT 30",
                Map.of("actor", actor, "owner", owner, "q", query), String.class);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> list(long actor, Filter filter, int page, int size) {
        var p = new HashMap<String, Object>();
        p.put("actor", actor);
        String from = where(filter, p);
        int limit = Math.clamp(size, 1, 100);
        boolean queue = "pending".equals(filter.status);
        String order = queue ? "s.position_id" : "done".equals(filter.status)
                ? "s.finished_at DESC,b.id" : "b.id DESC";
        long total = db.queryForObject("SELECT count(*) " + from, p, Long.class);
        long offset = Math.min(Math.max(0, page - 1) * (long) limit, Math.max(0, total - 1) / limit * limit);
        p.put("offset", offset);
        p.put("limit", limit);
        var rows = db.queryForList("""
                SELECT b.id,b.title,b.author,b.cover_url AS "coverUrl",b.cover_hidden AS "coverHidden",
                    b.format,u.username AS library,b.user_id AS owner,
                    (SELECT name FROM categories WHERE id=b.category_id) AS category,
                    (SELECT string_agg(t.name,' · ' ORDER BY t.name) FROM book_tags bt
                        JOIN tags t ON t.id=bt.tag_id WHERE bt.book_id=b.id) AS tags,
                    s.position_id AS position,s.finished_at AS finished,s.finished_by AS curator,
                    s.revision
                """ + from + " ORDER BY " + order + " LIMIT :limit OFFSET :offset", p);
        return Map.of("rows", rows, "total", total, "page", offset / limit + 1);
    }

    public long available(long actor, Batch batch) {
        var p = new HashMap<String, Object>();
        p.put("actor", actor);
        return db.queryForObject("SELECT count(*) " + candidates(batch, p), p, Long.class);
    }

    private String candidates(Batch batch, Map<String, Object> p) {
        return where(batch.filter, p) + (batch.excludeDone ? NEW : " AND s.position_id IS NULL");
    }

    @Transactional
    public Map<String, Long> enqueue(long actor, Batch batch) {
        var p = new HashMap<String, Object>();
        p.put("actor", actor);
        String from = candidates(batch, p);
        long requested;
        if (batch.ids != null) {
            if (batch.ids.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            p.put("ids", new HashSet<>(batch.ids));
            from += " AND b.id IN (:ids)";
            requested = batch.ids.size();
        } else if (batch.amount != null) {
            if (batch.amount <= 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            requested = batch.amount;
            p.put("amount", requested);
            from += " ORDER BY random() LIMIT :amount";
        } else if (batch.allMatching && batch.filter != null) {
            requested = db.queryForObject("SELECT count(*) " + where(batch.filter, p), p, Long.class);
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择入队范围");
        }
        // Order writes by book id to keep overlapping batches from locking in opposite order.
        int added = db.update("""
                INSERT INTO curation_state(book_id,position_id)
                SELECT id,nextval('curation_order') FROM (SELECT b.id
                """ + from + """
                ) candidates ORDER BY id
                ON CONFLICT(book_id) DO UPDATE SET position_id=excluded.position_id,
                    revision=curation_state.revision+1 WHERE curation_state.position_id IS NULL
                """, p);
        return Map.of("added", (long) added, "skipped", Math.max(0, requested - added));
    }

    @Transactional
    public void reset(long actor, Map<Long, Long> revisions) {
        for (var entry : new TreeMap<>(revisions).entrySet()) {
            int n = db.update("""
                    UPDATE curation_state s SET finished_at=NULL, finished_by=NULL, revision=revision+1
                    FROM books b WHERE b.id=s.book_id AND b.deleted_at IS NULL AND b.id=:id
                    AND s.position_id IS NULL AND s.finished_at IS NOT NULL AND s.revision=:revision AND
                    """ + ACCESS, Map.of("actor", actor, "id", entry.getKey(), "revision", entry.getValue()));
            if (n != 1) throw new ResponseStatusException(HttpStatus.CONFLICT, "整理状态已变化，请刷新");
        }
    }
}
