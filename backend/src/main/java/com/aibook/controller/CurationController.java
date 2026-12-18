package com.aibook.controller;

import com.aibook.model.entity.User;
import com.aibook.service.CurationCatalog;
import com.aibook.service.CurationWork;
import com.aibook.service.UserService;
import java.security.Principal;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/curation")
@RequiredArgsConstructor
public class CurationController {
    private final CurationCatalog catalog;
    private final CurationWork work;
    private final UserService users;

    private User actor(Principal principal) {
        return users.findByUsername(principal.getName());
    }

    @GetMapping
    public Map<String, Object> overview(Principal principal) {
        return catalog.overview(actor(principal).getId());
    }

    @GetMapping("/authors")
    public List<String> authors(Principal principal, @RequestParam long owner, @RequestParam String q) {
        return catalog.authors(actor(principal).getId(), owner, q);
    }

    @PostMapping("/books")
    public Map<String, Object> list(Principal principal, @RequestBody CurationCatalog.Filter filter,
                                    @RequestParam int page, @RequestParam int size) {
        return catalog.list(actor(principal).getId(), filter, page, size);
    }

    @PostMapping("/available")
    public long available(Principal principal, @RequestBody CurationCatalog.Batch batch) {
        return catalog.available(actor(principal).getId(), batch);
    }

    @PostMapping("/enqueue")
    public Map<String, Long> enqueue(Principal principal, @RequestBody CurationCatalog.Batch batch) {
        return catalog.enqueue(actor(principal).getId(), batch);
    }

    @PostMapping("/reset")
    public void reset(Principal principal, @RequestBody Map<Long, Long> revisions) {
        catalog.reset(actor(principal).getId(), revisions);
    }

    @GetMapping("/queue")
    public List<Map<String, Object>> queue(Principal principal) {
        return work.queue(actor(principal).getId());
    }

    @PostMapping("/open/{id}")
    public Map<String, Object> open(Principal principal, @PathVariable long id) {
        return work.open(actor(principal).getId(), id);
    }

    @GetMapping("/preview/{id}")
    public String preview(Principal principal, @PathVariable long id) {
        return work.preview(actor(principal).getId(), id);
    }

    @PostMapping("/submit")
    public void submit(Principal principal, @RequestPart CurationWork.Edit edit,
                       @RequestPart(required = false) MultipartFile file) {
        work.submit(actor(principal), edit, file);
    }

    @PutMapping("/layout")
    public void layout(Principal principal, @RequestParam String layout) {
        work.layout(actor(principal).getId(), layout);
    }

    @PostMapping("/members")
    public void share(Principal principal, @RequestParam String username) {
        work.share(actor(principal).getId(), username);
    }

    @DeleteMapping("/members/{id}")
    public void revoke(Principal principal, @PathVariable long id) {
        work.revoke(actor(principal).getId(), id);
    }
}
