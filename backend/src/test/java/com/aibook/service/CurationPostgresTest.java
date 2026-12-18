package com.aibook.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aibook.controller.CurationController;
import com.aibook.controller.GlobalExceptionHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.aibook.model.entity.Book;
import com.aibook.model.entity.User;
import com.aibook.repository.BookRepository;
import com.aibook.repository.UserRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

/** Run only against a disposable local PostgreSQL database. */
@EnabledIfEnvironmentVariable(named = "CURATION_TEST_PORT", matches = "[0-9]+")
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://127.0.0.1:${CURATION_TEST_PORT}/postgres",
        "spring.datasource.username=curator",
        "spring.datasource.password=${CURATION_TEST_PASSWORD}",
        "upload.path=target/curation-test-uploads"
})
class CurationPostgresTest {
    @Autowired CurationCatalog catalog;
    @Autowired CurationWork work;
    @Autowired UserRepository users;
    @Autowired BookRepository books;
    @Autowired CurationController controller;
    @Autowired ObjectMapper mapper;
    @Autowired GlobalExceptionHandler errors;

    private User account() {
        String name = UUID.randomUUID().toString();
        return users.save(User.builder().username(name).email(name + "@example.test").password("unused").build());
    }

    private CurationWork.Edit action(long id, String version, String action) {
        return new CurationWork.Edit(id, version, action, "新标题", "张三", "", "", "", "",
                "", null, null, List.of(), List.of("旅行"), null);
    }

    @Test
    void sharedQueuePersistsEditsAndRejectsStaleSubmissions() {
        User owner = account();
        User member = account();
        long actor = member.getId();
        var book = books.save(Book.builder().user(owner).title("初稿").notes("私人笔记").build());
        long id = book.getId();
        var batch = new CurationCatalog.Batch(null, List.of(id), null, false, false);
        assertThat(catalog.enqueue(actor, batch)).containsEntry("added", 0L);
        work.share(owner.getId(), member.getUsername());
        assertThat(catalog.enqueue(actor, batch)).containsEntry("added", 1L);
        assertThat(catalog.enqueue(actor, batch)).containsEntry("skipped", 1L);
        assertThat(work.queue(owner.getId())).hasSize(1);
        var first = work.open(actor, id);
        assertThat(first).doesNotContainKeys("notes", "filePath");
        String version = first.get("version").toString();
        work.submit(member, action(id, version, "finish"), null);
        assertThatThrownBy(() -> work.submit(owner, action(id, version, "finish"), null))
                .isInstanceOf(ResponseStatusException.class);
        assertThat(books.findById(id).orElseThrow().getTitle()).isEqualTo("新标题");
        assertThat(catalog.overview(actor)).containsEntry("done", 1L).containsEntry("today", 1L);
        assertThat(catalog.authors(actor, owner.getId(), "张")).contains("张三");
        catalog.enqueue(actor, batch);
        var reopened = work.open(actor, id);
        assertThat((List<?>) reopened.get("tagIds")).hasSize(1);
        work.submit(member, action(id, reopened.get("version").toString(), "remove"), null);
        assertThat(catalog.overview(actor)).containsEntry("done", 1L);
        var filter = new CurationCatalog.Filter(null, "标题", "done", null, null,
                0L, null, false, false, member.getUsername());
        var results = catalog.list(actor, filter, 1, 36);
        assertThat(results).containsEntry("total", 1L);
        var row = (Map<?, ?>) ((List<?>) results.get("rows")).getFirst();
        catalog.reset(actor, Map.of(id, (Long) row.get("revision")));
        assertThat(catalog.overview(actor)).containsEntry("done", 0L).containsEntry("week", 1L);
        work.revoke(owner.getId(), actor);
        assertThat(catalog.overview(actor)).containsEntry("total", 0L);
    }

    @Test
    void randomDrawExcludesDuplicatesAndSkipMovesToTail() {
        var owner = account();
        long actor = owner.getId();
        for (int i = 0; i < 8; i++) {
            books.save(Book.builder().user(owner).title("样书" + i).format("epub").build());
        }
        var filter = new CurationCatalog.Filter(actor, "样书", null, "EPUB", "empty",
                0L, 0L, false, false, null);
        var batch = new CurationCatalog.Batch(filter, null, 5, true, false);
        assertThat(catalog.available(actor, batch)).isEqualTo(8);
        assertThat(catalog.enqueue(actor, batch)).containsEntry("added", 5L);
        assertThat(catalog.enqueue(actor, batch)).containsEntry("added", 3L);
        var queue = work.queue(actor);
        assertThat(queue).hasSize(8);
        long id = (Long) queue.getFirst().get("id");
        String version = work.open(actor, id).get("version").toString();
        work.submit(owner, action(id, version, "skip"), null);
        assertThat(work.queue(actor).getLast()).containsEntry("id", id);
        assertThatThrownBy(() -> work.submit(owner, action(id, version, "finish"), null))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void multipartRollbackAndContinuation() throws Exception {
        var owner = account();
        long actor = owner.getId();
        var book = books.save(Book.builder().user(owner).title("原始标题").onShelf(true).build());
        long id = book.getId();
        var filter = new CurationCatalog.Filter(actor, null, "all", null, null, null,
                null, null, null, null);
        catalog.enqueue(actor, new CurationCatalog.Batch(filter, null, null, false, true));
        String version = work.open(actor, id).get("version").toString();
        var mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(errors).build();
        var edit = new MockMultipartFile("edit", "blob", "application/json",
                mapper.writeValueAsBytes(action(id, version, "save")));
        var emptyCover = new MockMultipartFile("file", "bad.png", "image/png", new byte[0]);
        mvc.perform(multipart("/api/curation/submit").file(edit).file(emptyCover)
                        .principal(owner::getUsername))
                .andExpect(status().isBadRequest());
        assertThat(books.findById(id).orElseThrow().getTitle()).isEqualTo("原始标题");
        assertThat(work.open(actor, id)).containsEntry("version", version);
        mvc.perform(multipart("/api/curation/submit").file(edit).principal(owner::getUsername))
                .andExpect(status().isOk());
        assertThat(work.queue(actor).getFirst()).containsEntry("resume", true);
        var saved = work.open(actor, id);
        assertThat(saved).containsEntry("title", "新标题");
        var finish = mapper.valueToTree(saved);
        ((com.fasterxml.jackson.databind.node.ObjectNode) finish).put("action", "finish");
        mvc.perform(multipart("/api/curation/submit").file(new MockMultipartFile(
                        "edit", "blob", "application/json", mapper.writeValueAsBytes(finish)))
                        .principal(owner::getUsername))
                .andExpect(status().isOk());
        assertThat(work.queue(actor)).isEmpty();
        assertThat(books.findById(id).orElseThrow().getOnShelf()).isTrue();
    }
}
