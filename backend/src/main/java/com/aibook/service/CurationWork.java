package com.aibook.service;

import com.aibook.dto.BookDTO;
import com.aibook.model.entity.Book;
import com.aibook.model.entity.User;
import com.aibook.repository.BookRepository;
import com.aibook.repository.UserRepository;
import java.math.BigDecimal;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class CurationWork {
    private final NamedParameterJdbcTemplate db;
    private final BookRepository books;
    private final UserRepository users;
    private final BookService service;
    private final BookCoverService covers;
    private final BookParsingService parsing;
    private final TagService tags;

    public record Edit(long id, String version, String action, String title, String author,
                       String publisher, String publishDate, String isbn, String description,
                       String seriesName, BigDecimal seriesIndex, Long categoryId, List<Long> tagIds,
                       List<String> newTags, String coverUrl) {}

    @Transactional
    public void share(long owner, String username) {
        User member = users.findByUsername(username.strip())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "账号不存在"));
        if (member.getId() == owner) throw new IllegalArgumentException("无需授权给自己");
        db.update("""
                INSERT INTO curation_access(owner_id,member_id) VALUES (:owner,:member)
                ON CONFLICT DO NOTHING
                """, Map.of("owner", owner, "member", member.getId()));
    }

    public void revoke(long owner, long member) {
        db.update("DELETE FROM curation_access WHERE owner_id=:owner AND member_id=:member",
                Map.of("owner", owner, "member", member));
    }

    public void layout(long actor, String layout) {
        if (!Set.of("list", "grid").contains(layout)) throw new IllegalArgumentException("无效视图");
        db.update("""
                INSERT INTO curation_cursor(actor_id,layout) VALUES (:actor,:layout)
                ON CONFLICT(actor_id) DO UPDATE SET layout=excluded.layout
                """, Map.of("actor", actor, "layout", layout));
    }

    private void remember(long actor, long position) {
        db.update("""
                INSERT INTO curation_cursor(actor_id,position_id) VALUES (:actor,:position)
                ON CONFLICT(actor_id) DO UPDATE SET position_id=excluded.position_id
                """, Map.of("actor", actor, "position", position));
    }

    public List<Map<String, Object>> queue(long actor) {
        return db.queryForList("""
                SELECT b.id,b.title,b.author,b.cover_url AS "coverUrl",b.cover_hidden AS "coverHidden",
                    u.username AS library,s.position_id AS position,
                    s.position_id >= coalesce((SELECT position_id FROM curation_cursor
                        WHERE actor_id=:actor),0) AS resume
                """ + CurationCatalog.BASE + CurationCatalog.PENDING + " ORDER BY s.position_id",
                Map.of("actor", actor));
    }

    private record Item(Book book, long position, long revision) {}

    private Item locked(long actor, long id) {
        var rows = db.query("""
                        SELECT b.user_id,s.position_id,s.revision
                        FROM books b JOIN curation_state s ON s.book_id=b.id
                        WHERE b.deleted_at IS NULL AND b.id=:id AND s.position_id IS NOT NULL AND
                        """ + CurationCatalog.ACCESS + " FOR UPDATE OF b,s",
                Map.of("actor", actor, "id", id),
                (rs, i) -> new long[]{rs.getLong(1), rs.getLong(2), rs.getLong(3)});
        if (rows.isEmpty()) throw conflict();
        var row = rows.getFirst();
        var owner = users.getReferenceById(row[0]);
        return new Item(books.findOwnedBookForUpdate(id, owner).orElseThrow(CurationWork::conflict),
                row[1], row[2]);
    }

    private static ResponseStatusException conflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "书籍或队列已变化，请刷新核对后再提交");
    }

    private String version(Item item) {
        var book = item.book;
        var ids = book.getTags().stream().map(t -> t.getId()).sorted().toList();
        return item.revision + "/" + book.getUpdatedAt() + "/" + ids;
    }

    @Transactional
    public Map<String, Object> open(long actor, long id) {
        Item item = locked(actor, id);
        Book b = item.book;
        var dto = service.convertToDTO(b);
        // Never expose the owner's private notes, shelf state, or full filesystem paths.
        var data = new LinkedHashMap<String, Object>();
        data.put("id", id);
        data.put("owner", b.getUser().getId());
        data.put("version", version(item));
        data.put("title", b.getTitle());
        data.put("author", b.getAuthor());
        data.put("publisher", b.getPublisher());
        data.put("publishDate", b.getPublishDate());
        data.put("isbn", b.getIsbn());
        data.put("description", b.getDescription());
        data.put("seriesName", b.getSeriesName());
        data.put("seriesIndex", b.getSeriesIndex());
        data.put("categoryId", dto.getCategoryId());
        data.put("tagIds", dto.getTags().stream().map(t -> t.getId()).toList());
        data.put("coverUrl", b.getCoverUrl());
        data.put("coverHidden", b.getCoverHidden());
        data.put("own", actor == b.getUser().getId());
        var names = db.queryForList("""
                SELECT display_name FROM book_versions WHERE book_id=:id AND primary_version
                ORDER BY id LIMIT 1
                """, Map.of("id", id), String.class);
        String path = names.isEmpty() ? Objects.toString(b.getFilePath(), "") : names.getFirst();
        data.put("filename", path.substring(Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\')) + 1));
        remember(actor, item.position);
        return data;
    }

    @Transactional
    public String preview(long actor, long id) {
        var intro = parsing.previewIntroduction(locked(actor, id).book);
        return intro == null ? "当前文件无法提取预览，请由书库主人打开阅读器查看。" : intro.text();
    }

    @Transactional
    public void submit(User actor, Edit edit, MultipartFile file) {
        Item item = locked(actor.getId(), edit.id);
        if (!version(item).equals(edit.version)) throw conflict();
        boolean finish = "finish".equals(edit.action);
        boolean save = "save".equals(edit.action);
        if (finish || save) apply(actor.getId(), item.book, edit, file);
        String change = switch (edit.action) {
            case "save" -> "position_id=position_id";
            case "finish" -> "position_id=NULL,finished_by=:name,finished_at=localtimestamp";
            case "remove" -> "position_id=NULL";
            case "skip" -> "position_id=nextval('curation_order')";
            default -> throw new IllegalArgumentException("无效操作");
        };
        var p = Map.of("actor", actor.getId(), "id", edit.id, "revision", item.revision,
                "name", actor.getUsername());
        int count = db.update("UPDATE curation_state SET revision=revision+1," + change
                + " WHERE book_id=:id AND revision=:revision AND position_id IS NOT NULL", p);
        if (count != 1) throw conflict();
        if (finish) {
            db.update("""
                    INSERT INTO curation_history(book_id,actor_id,finished_at)
                    VALUES (:id,:actor,localtimestamp)
                    """, p);
        }
        remember(actor.getId(), item.position);
    }

    private void apply(long actor, Book book, Edit e, MultipartFile file) {
        if (e.title == null || e.title.isBlank()) throw new IllegalArgumentException("请填写书名");
        var owner = book.getUser();
        var patch = new BookDTO();
        if (!same(e.title, book.getTitle())) patch.setTitle(e.title.strip());
        if (!same(e.author, book.getAuthor())) patch.setAuthor(e.author);
        if (!same(e.isbn, book.getIsbn())) patch.setIsbn(e.isbn);
        if (!same(e.publisher, book.getPublisher())) patch.setPublisher(e.publisher);
        if (!same(e.publishDate, book.getPublishDate())) patch.setPublishDate(e.publishDate);
        if (!same(e.description, book.getDescription())) patch.setDescription(e.description);
        boolean sameIndex = e.seriesIndex == null ? book.getSeriesIndex() == null
                : book.getSeriesIndex() != null && e.seriesIndex.compareTo(book.getSeriesIndex()) == 0;
        if (!same(e.seriesName, book.getSeriesName()) || !sameIndex) {
            patch.setSeriesName(Objects.toString(e.seriesName, ""));
            patch.setSeriesIndex(e.seriesIndex);
        }
        if (file == null && e.coverUrl != null && !same(e.coverUrl, book.getCoverUrl())) {
            if (!e.coverUrl.matches("https?://[^\\s]+")) throw new IllegalArgumentException("封面地址无效");
            patch.setCoverUrl(e.coverUrl);
        }
        if (patch.getTitle() != null || patch.getAuthor() != null || patch.getIsbn() != null
                || patch.getPublisher() != null || patch.getPublishDate() != null
                || patch.getDescription() != null || patch.getSeriesName() != null
                || patch.getCoverUrl() != null) {
            service.updateBookMetadata(e.id, patch, owner);
        }
        Long category = book.getCategory() == null ? null : book.getCategory().getId();
        if (!Objects.equals(category, e.categoryId)) {
            service.updateBookCategory(e.id, e.categoryId, owner);
        }
        var selected = new LinkedHashSet<>(Objects.requireNonNull(e.tagIds));
        if (e.newTags != null) {
            for (String name : e.newTags) selected.add(tags.createTag(owner, name, "#64748B").getId());
        }
        var original = book.getTags().stream().map(t -> t.getId()).toList();
        if (selected.size() != original.size() || !selected.containsAll(original)) {
            service.updateBookTags(e.id, List.copyOf(selected), owner);
        }
        if (e.categoryId != null) recent(actor, "category", e.categoryId);
        for (Long tag : selected) recent(actor, "tag", tag);
        if (file != null) covers.upload(book, file);
    }

    private boolean same(String a, String b) {
        return Objects.toString(a, "").equals(Objects.toString(b, ""));
    }

    private void recent(long actor, String kind, long id) {
        db.update("""
                INSERT INTO curation_recent(actor_id,kind,item_id,used_at)
                VALUES (:actor,:kind,:id,localtimestamp)
                ON CONFLICT(actor_id,kind,item_id) DO UPDATE SET used_at=excluded.used_at
                """, Map.of("actor", actor, "kind", kind, "id", id));
    }
}
