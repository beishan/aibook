package com.aibook.controller;

import com.aibook.service.AiModelManagementService;
import com.aibook.service.BookOrganizationBatchService;
import com.aibook.service.UserService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/books/metadata-organization/batches")
@RequiredArgsConstructor
public class BookOrganizationBatchController {
    private final BookOrganizationBatchService batches;
    private final AiModelManagementService models;
    private final UserService users;

    public record CreateRequest(List<Long> bookIds, String modelId) {}

    public record ApplyRequest(String suggestionRevision, List<String> fields) {}

    public record BatchApplyRequest(List<BookOrganizationBatchService.ApplySelection> selections) {}

    public record BatchUndoRequest(List<Long> itemIds) {}

    @GetMapping
    public List<BookOrganizationBatchService.JobSummary> list(Authentication authentication) {
        return batches.list(users.findByUsername(authentication.getName()));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public BookOrganizationBatchService.JobView create(Authentication authentication, @RequestBody CreateRequest request) {
        var user = users.findByUsername(authentication.getName());
        return batches.create(request.bookIds(), models.resolveMetadataModel(request.modelId()), user);
    }

    @GetMapping("/{jobId}")
    public BookOrganizationBatchService.JobView get(Authentication authentication, @PathVariable Long jobId) {
        return batches.get(jobId, users.findByUsername(authentication.getName()));
    }

    @PostMapping("/{jobId}/retry")
    public BookOrganizationBatchService.JobView retry(Authentication authentication, @PathVariable Long jobId) {
        return batches.retryFailed(jobId, users.findByUsername(authentication.getName()));
    }

    @PostMapping("/{jobId}/items/{itemId}/apply")
    public BookOrganizationBatchService.ItemView apply(Authentication authentication, @PathVariable Long jobId,
            @PathVariable Long itemId, @RequestBody ApplyRequest request) {
        return batches.apply(jobId, itemId, request.suggestionRevision(), request.fields(),
                users.findByUsername(authentication.getName()));
    }

    @PostMapping("/{jobId}/apply")
    public List<BookOrganizationBatchService.ApplyOutcome> applyMany(
            Authentication authentication, @PathVariable Long jobId, @RequestBody BatchApplyRequest request) {
        return batches.applyMany(jobId, request.selections(), users.findByUsername(authentication.getName()));
    }

    @PostMapping("/{jobId}/undo")
    public List<BookOrganizationBatchService.UndoOutcome> undoBatch(Authentication authentication,
            @PathVariable Long jobId, @RequestBody BatchUndoRequest request) {
        return batches.undoBatch(jobId, request.itemIds(), users.findByUsername(authentication.getName()));
    }

    @PostMapping("/{jobId}/items/{itemId}/undo")
    public BookOrganizationBatchService.UndoOutcome undo(Authentication authentication, @PathVariable Long jobId,
            @PathVariable Long itemId) {
        return batches.undo(jobId, itemId, users.findByUsername(authentication.getName()));
    }

    @PostMapping("/{jobId}/items/{itemId}/regenerate")
    public BookOrganizationBatchService.ItemView regenerate(Authentication authentication, @PathVariable Long jobId,
            @PathVariable Long itemId) {
        return batches.regenerate(jobId, itemId, users.findByUsername(authentication.getName()));
    }
}
