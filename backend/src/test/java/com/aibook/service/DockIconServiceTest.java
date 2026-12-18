package com.aibook.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aibook.dto.DockIconStatusDTO;
import com.aibook.model.entity.User;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

class DockIconServiceTest {

    @TempDir
    Path tempDir;

    private DockIconService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new DockIconService();
        ReflectionTestUtils.setField(service, "uploadPath", tempDir.toString());
        user = User.builder().id(7L).username("reader").build();
    }

    @Test
    void storesReadsAndDeletesCustomIcon() throws Exception {
        byte[] png = new byte[] {
            (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A
        };

        DockIconStatusDTO status = service.upload(user, "library", new MockMultipartFile(
                "file", "library.png", "image/png", png));

        assertThat(status.icons()).containsExactly("library");
        assertThat(status.userId()).isEqualTo(7L);
        assertThat(status.versions()).containsOnlyKeys("library");
        assertThat(status.versions().get("library")).isPositive();
        DockIconService.DockIconContent content = service.getIcon(user, "library");
        assertThat(content.contentType()).isEqualTo("image/png");
        assertThat(Files.readAllBytes(content.path())).isEqualTo(png);

        assertThat(service.delete(user, "library").icons()).isEmpty();
        assertThat(content.path()).doesNotExist();
    }

    @Test
    void storesPersonalLibraryIconIndependentlyFromBooksIcon() {
        byte[] png = new byte[] {
            (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A
        };
        var file = new MockMultipartFile("file", "icon.png", "image/png", png);
        service.upload(user, "library", file);

        var status = service.upload(user, "libraries", file);

        assertThat(status.icons()).containsExactlyInAnyOrder("library", "libraries");
        assertThat(service.getIcon(user, "libraries").path()).hasBinaryContent(png);
        assertThat(service.delete(user, "libraries").icons()).containsExactly("library");
        assertThat(service.upload(user, "curation", file).icons()).containsExactlyInAnyOrder("library", "curation");
        assertThat(service.getIcon(user, "curation").path()).hasBinaryContent(png);
        assertThat(service.delete(user, "curation").icons()).containsExactly("library");
        assertThat(service.getIcon(user, "library").path()).hasBinaryContent(png);
    }

    @Test
    void replacesPreviousIconFormat() {
        byte[] png = new byte[] {
            (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A
        };
        byte[] jpeg = new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
        service.upload(user, "home", new MockMultipartFile(
                "file", "home.png", "image/png", png));

        service.upload(user, "home", new MockMultipartFile(
                "file", "home.jpg", "image/jpeg", jpeg));

        assertThat(service.getIcon(user, "home").contentType()).isEqualTo("image/jpeg");
        assertThat(tempDir.resolve("dock-icons/7/home.png")).doesNotExist();
    }

    @Test
    void storesEmptyAndFullTrashIconsIndependently() {
        byte[] emptyPng = new byte[] {
            (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1
        };
        byte[] fullPng = new byte[] {
            (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 2
        };

        service.upload(user, "trashEmpty", new MockMultipartFile(
                "file", "empty.png", "image/png", emptyPng));
        service.upload(user, "trashFull", new MockMultipartFile(
                "file", "full.png", "image/png", fullPng));

        assertThat(service.getStatus(user).icons())
                .contains("trashEmpty", "trashFull");
        assertThat(service.getIcon(user, "trashEmpty").path())
                .hasBinaryContent(emptyPng);
        assertThat(service.getIcon(user, "trashFull").path())
                .hasBinaryContent(fullPng);
    }

    @Test
    void storesCrawlerIcon() {
        byte[] png = new byte[] {
            (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A
        };

        DockIconStatusDTO status = service.upload(user, "crawler", new MockMultipartFile(
                "file", "crawler.png", "image/png", png));

        assertThat(status.icons()).containsExactly("crawler");
        assertThat(service.getIcon(user, "crawler").path()).hasBinaryContent(png);
    }

    @Test
    void storesReadingStatisticsIcon() {
        byte[] png = new byte[] {
            (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A
        };

        DockIconStatusDTO status = service.upload(user, "statistics", new MockMultipartFile(
                "file", "statistics.png", "image/png", png));

        assertThat(status.icons()).containsExactly("statistics");
        assertThat(service.getIcon(user, "statistics").path()).hasBinaryContent(png);
    }

    @Test
    void rejectsInvalidNameAndFakeImage() {
        MockMultipartFile fake = new MockMultipartFile(
                "file", "fake.png", "image/png", "not-an-image".getBytes());

        assertBadRequest(() -> service.upload(user, "other", fake));
        assertBadRequest(() -> service.upload(user, "settings", fake));
    }

    private void assertBadRequest(Runnable operation) {
        assertThatThrownBy(operation::run)
                .isInstanceOfSatisfying(ResponseStatusException.class, exception ->
                        assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    }
}
