package com.aibook.controller;

import com.aibook.service.UserService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/user/preferences/android-shelf-pins")
@RequiredArgsConstructor
public class AndroidShelfPinController {
    private final JdbcTemplate jdbc;
    private final UserService users;

    public record Change(List<String> keys, boolean pinned) {}

    @GetMapping
    public List<String> get(Authentication authentication) {
        return pins(users.findByUsername(authentication.getName()).getId());
    }

    @Transactional
    @PutMapping
    public List<String> update(Authentication authentication, @RequestBody Change change) {
        if (change.keys() == null || change.keys().isEmpty() || change.keys().size() > 200
                || change.keys().stream().anyMatch(key -> key == null
                        || !key.matches("(server:[1-9][0-9]{0,18}|sha:[a-f0-9]{64}|local:[a-zA-Z0-9-]{1,64})"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "置顶书籍标识无效");
        }
        long userId = users.findByUsername(authentication.getName()).getId();
        jdbc.queryForObject("SELECT id FROM users WHERE id = ? FOR UPDATE", Long.class, userId);
        var result = new LinkedHashSet<String>();
        if (change.pinned()) {
            result.addAll(change.keys());
        }
        result.addAll(pins(userId));
        if (!change.pinned()) {
            result.removeAll(change.keys());
        }
        if (result.size() > 1000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "最多置顶 1000 本书");
        }
        jdbc.update("""
                INSERT INTO user_preferences (user_id, created_at, updated_at, android_shelf_pins)
                VALUES (?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, ?)
                ON CONFLICT (user_id) DO UPDATE SET
                    android_shelf_pins = EXCLUDED.android_shelf_pins, updated_at = CURRENT_TIMESTAMP
                """, userId, String.join(",", result));
        return new ArrayList<>(result);
    }

    private List<String> pins(long userId) {
        var rows = jdbc.queryForList(
                "SELECT android_shelf_pins FROM user_preferences WHERE user_id = ?", String.class, userId);
        return rows.isEmpty() || rows.get(0) == null || rows.get(0).isBlank()
                ? List.of() : Arrays.asList(rows.get(0).split(","));
    }
}
