package com.aibook.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aibook.model.entity.ReaderBookPreference;
import com.aibook.model.entity.User;
import com.aibook.repository.ReaderBookPreferenceRepository;
import com.aibook.service.UserService;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

class ReaderBookPreferenceControllerTest {

    private final UserService users = mock(UserService.class);
    private final ReaderBookPreferenceRepository repository = mock(ReaderBookPreferenceRepository.class);
    private final ReaderBookPreferenceController controller =
            new ReaderBookPreferenceController(users, repository);
    private final TestingAuthenticationToken auth = new TestingAuthenticationToken("alice", null);

    @Test
    void updatesOnlyAuthenticatedUsersBookAndCanRemoveOverrides() {
        User alice = User.builder().id(1L).username("alice").build();
        User bob = User.builder().id(2L).username("bob").build();
        when(users.findByUsername("alice")).thenReturn(alice);
        when(users.findByUsername("bob")).thenReturn(bob);
        var row = new ReaderBookPreference(alice, "cloud-42");
        when(repository.findByUserAndBookKey(alice, "cloud-42")).thenReturn(Optional.of(row));
        var options = Map.of("fontScale", "1.25");
        assertEquals(options, controller.save(auth, "cloud-42", options));
        verify(repository).save(row);
        assertEquals(options, controller.get(auth, "cloud-42"));
        assertEquals(Map.of(), controller.get(new TestingAuthenticationToken("bob", null), "cloud-42"));
        verify(repository).findByUserAndBookKey(bob, "cloud-42");
        assertEquals(Map.of(), controller.save(auth, "cloud-42", Map.of()));
        verify(repository).delete(row);
    }

    @Test
    void themeUpdatesMergeByIdAndOnlyRemoveRequestedEntries() {
        User alice = User.builder().id(1L).username("alice").build();
        when(users.findByUsername("alice")).thenReturn(alice);
        var row = new ReaderBookPreference(alice, "themes");
        var first = "a".repeat(32);
        var second = "b".repeat(32);
        row.replaceOptions(Map.of(first, "rain"));
        when(repository.findByUserAndBookKey(alice, "themes")).thenReturn(Optional.of(row));
        assertEquals(Map.of(first, "rain", second, "moon"),
                controller.save(auth, "themes", Map.of(second, "moon")));
        assertEquals(Map.of(second, "moon"), controller.save(auth, "themes", Map.of(first, "")));
        assertEquals(Map.of(), controller.save(auth, "themes", Map.of(second, "")));
        verify(repository).delete(row);
        assertThrows(ResponseStatusException.class,
                () -> controller.save(auth, "themes", Map.of(first, "x".repeat(2049))));
        assertThrows(ResponseStatusException.class,
                () -> controller.save(auth, "themes", Map.of("bad", "x")));
    }

    @Test
    void rejectsInvalidKeysAndOversizedValues() {
        assertThrows(ResponseStatusException.class,
                () -> controller.save(auth, "invalid", Map.of()));
        assertThrows(ResponseStatusException.class,
                () -> controller.save(auth, "local-42", Map.of("theme", "x".repeat(129))));
    }
}
