package com.aibook.controller;

import com.aibook.model.entity.ReaderBookPreference;
import com.aibook.model.entity.User;
import com.aibook.repository.ReaderBookPreferenceRepository;
import com.aibook.service.UserService;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/user/preferences/android-reader/{key}")
@RequiredArgsConstructor
public class ReaderBookPreferenceController {

    private final UserService users;
    private final ReaderBookPreferenceRepository preferences;

    @GetMapping
    public Map<String, String> get(Authentication auth, @PathVariable String key) {
        User user = users.findByUsername(auth.getName());
        return preferences.findByUserAndBookKey(user, key)
                .map(ReaderBookPreference::getOptions)
                .orElseGet(Map::of);
    }

    @PutMapping
    @Transactional
    public Map<String, String> save(
            Authentication auth, @PathVariable String key, @RequestBody Map<String, String> options) {
        boolean library = "themes".equals(key);
        if (library) {
            if (options.size() > 128 || options.entrySet().stream().anyMatch(entry ->
                    !entry.getKey().matches("[a-f0-9]{32}") || entry.getValue() == null
                            || entry.getValue().length() > 2048)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "阅读主题格式错误");
            }
        } else if (!key.matches("(cloud|local)-[a-zA-Z0-9_-]{1,88}")
                || options.size() > (options.containsKey("backdrop") ? 25 : 24)
                || options.entrySet().stream().anyMatch(entry ->
                        !entry.getKey().matches("[a-zA-Z]{1,40}") || entry.getValue() == null
                                || entry.getValue().length() > 128)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "阅读设置格式错误");
        }
        User user = users.findByUsername(auth.getName());
        var existing = preferences.findByUserAndBookKey(user, key);
        if (library) {
            // Merge by ID so a device reconnecting with an offline edit keeps other themes.
            var merged = new HashMap<>(existing.map(ReaderBookPreference::getOptions).orElseGet(Map::of));
            options.forEach((id, value) -> {
                if (value.isEmpty()) {
                    merged.remove(id);
                } else {
                    merged.put(id, value);
                }
            });
            if (merged.size() > 64) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "最多保存 64 个阅读主题");
            }
            options = merged;
        }
        if (options.isEmpty()) {
            existing.ifPresent(preferences::delete);
            return Map.of();
        }
        var preference = existing.orElseGet(() -> new ReaderBookPreference(user, key));
        preference.replaceOptions(options);
        preferences.save(preference);
        return preference.getOptions();
    }
}
