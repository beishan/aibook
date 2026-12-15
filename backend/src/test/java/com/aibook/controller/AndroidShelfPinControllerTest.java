package com.aibook.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.aibook.model.entity.User;
import com.aibook.service.UserService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

class AndroidShelfPinControllerTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final UserService users = mock(UserService.class);
    private final AndroidShelfPinController controller = new AndroidShelfPinController(jdbc, users);

    @Test
    void pinsSelectedBooksFirstWithoutDuplicatingExistingPins() {
        when(users.findByUsername("reader")).thenReturn(User.builder().id(5L).build());
        when(jdbc.queryForList(anyString(), eq(String.class), eq(5L)))
                .thenReturn(List.of("server:10,server:12"));

        var result = controller.update(
                new UsernamePasswordAuthenticationToken("reader", null),
                new AndroidShelfPinController.Change(List.of("server:12", "server:14"), true));

        assertEquals(List.of("server:12", "server:14", "server:10"), result);
        verify(jdbc).update(contains("ON CONFLICT (user_id)"), eq(5L), eq("server:12,server:14,server:10"));
    }

    @Test
    void readsAndUpdatesPinsUnderTheAuthenticatedAccount() {
        when(users.findByUsername("reader")).thenReturn(User.builder().id(5L).build());
        when(users.findByUsername("other")).thenReturn(User.builder().id(6L).build());
        when(jdbc.queryForList(anyString(), eq(String.class), eq(5L)))
                .thenReturn(List.of("server:10,server:12"));
        when(jdbc.queryForList(anyString(), eq(String.class), eq(6L)))
                .thenReturn(List.of("server:99"));

        var result = controller.update(
                new UsernamePasswordAuthenticationToken("reader", null),
                new AndroidShelfPinController.Change(List.of("server:10"), false));

        assertEquals(List.of("server:12"), result);
        assertEquals(List.of("server:99"),
                controller.get(new UsernamePasswordAuthenticationToken("other", null)));
        verify(jdbc).update(contains("ON CONFLICT (user_id)"), eq(5L), eq("server:12"));
    }

    @Test
    void rejectsInvalidBookKeysBeforeReadingOrWritingPreferences() {
        assertThrows(ResponseStatusException.class, () -> controller.update(
                new UsernamePasswordAuthenticationToken("reader", null),
                new AndroidShelfPinController.Change(List.of("server:10,server:12"), true)));

        verifyNoInteractions(jdbc, users);
    }
}
