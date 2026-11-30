package com.aibook.controller;

import com.aibook.dto.BookDTO;
import com.aibook.service.AiModelManagementService;
import com.aibook.service.BookMetadataAiService;
import com.aibook.service.BookService;
import com.aibook.service.ChapterDirectoryPreviewService;
import com.aibook.service.UserService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/books")
public class BookMetadataAiController {
    private final BookMetadataAiService metadataAiService;
    private final AiModelManagementService models;
    private final BookService bookService;
    private final ChapterDirectoryPreviewService directoryPreviews;
    private final UserService userService;

    @GetMapping("/metadata-organization/status")
    public Map<String, Boolean> status() {
        return Map.of("configured", metadataAiService.hasEndpoint());
    }

    @GetMapping("/metadata-organization/models")
    public AiModelManagementService.MetadataModelOptions models() {
        return models.metadataModelOptions();
    }

    @GetMapping("/{id}/metadata-organization/chapter-preview")
    public ChapterDirectoryPreviewService.Preview chapterPreview(
            Authentication authentication, @PathVariable Long id, @RequestParam Long versionId) {
        return directoryPreviews.preview(id, versionId, userService.findByUsername(authentication.getName()));
    }

    public record ChapterCountRequest(Long versionId, String revision) {}

    @PostMapping("/{id}/metadata-organization/chapter-count")
    public ChapterDirectoryPreviewService.CountUpdate applyChapterCount(
            Authentication authentication, @PathVariable Long id, @RequestBody ChapterCountRequest request) {
        return directoryPreviews.applyCount(id, request.versionId(), request.revision(),
                userService.findByUsername(authentication.getName()));
    }

    @PostMapping("/{id}/metadata-organization/preview")
    public List<BookMetadataAiService.Suggestion> preview(Authentication authentication, @PathVariable Long id,
            @RequestParam(required = false) String modelId) {
        var user = userService.findByUsername(authentication.getName());
        return metadataAiService.previewWithModel(id, user, models.resolveMetadataModel(modelId));
    }

    @PostMapping("/{id}/metadata-organization/apply")
    public BookDTO apply(
            Authentication authentication,
            @PathVariable Long id,
            @RequestBody List<BookService.MetadataEdit> edits) {
        return bookService.applyMetadataOrganization(id, edits, userService.findByUsername(authentication.getName()));
    }
}
