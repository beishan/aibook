package com.aibook.controller;

import com.aibook.service.BookEmbeddingIndexService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai-models/semantic-index")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class BookEmbeddingIndexController {
    private final BookEmbeddingIndexService index;

    @GetMapping
    public BookEmbeddingIndexService.Status status() {
        return index.status();
    }
}
