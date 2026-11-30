package com.aibook.controller;

import com.aibook.service.AiModelManagementService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai-models")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AiModelManagementController {
    private final AiModelManagementService models;

    @GetMapping
    public AiModelManagementService.Overview overview() {
        return models.overview();
    }

    @PostMapping("/{id}/activate")
    public Map<String, String> activate(@PathVariable String id) {
        return Map.of("defaultMetadataModel", models.activateMetadataModel(id));
    }

    @PostMapping("/{id}/download/cancel")
    public AiModelManagementService.Download cancel(@PathVariable String id) {
        return models.cancel(id);
    }

    @PostMapping("/{id}/download")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public AiModelManagementService.Download download(@PathVariable String id) {
        return models.start(id);
    }
}
