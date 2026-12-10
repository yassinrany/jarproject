package com.linkup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;

import com.linkup.auth.AuthService;
import com.linkup.auth.UserResponse;
import com.linkup.groups.GroupResponse;
import com.linkup.groups.GroupService;
import com.linkup.messages.MessageRepository;
import com.linkup.messages.StoredMessage;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:sqlite:file:linkup-test?mode=memory&cache=shared",
        "spring.datasource.hikari.maximum-pool-size=1"
})
class LinkupApplicationTests {

    @Autowired
    private AuthService authService;

    @Autowired
    private GroupService groupService;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void memberThreeDatabaseAccountsGroupsAndMessagePersistenceWork() {
        UserResponse alice = authService.register("alice_test", "secret123");
        UserResponse bob = authService.register("bob_test", "secret456");

        assertTrue(alice.userId() > 0);
        assertNotEquals("secret123", jdbcTemplate.queryForObject(
                "SELECT password_hash FROM Users WHERE user_id = ?",
                String.class, alice.userId()));

        ResponseStatusException duplicate = assertThrows(
                ResponseStatusException.class,
                () -> authService.register("ALICE_TEST", "another123"));
        assertEquals(HttpStatus.CONFLICT, duplicate.getStatusCode());

        GroupResponse group = groupService.createGroup(
                alice.userId(), "Test group", List.of(bob.userId()));
        assertTrue(group.memberIds().contains(alice.userId()));
        assertTrue(group.memberIds().contains(bob.userId()));

        List<GroupResponse> bobGroups = groupService.getGroupsForUser(bob.userId());
        assertEquals(1, bobGroups.size());
        assertEquals(group.groupId(), bobGroups.get(0).groupId());

        String clientMessageId = UUID.randomUUID().toString();
        StoredMessage first = messageRepository.insertOrReturnExisting(
                alice.userId(), null, group.groupId(), clientMessageId, "hello group");
        StoredMessage retry = messageRepository.insertOrReturnExisting(
                alice.userId(), null, group.groupId(), clientMessageId, "hello group");

        assertEquals(first.id(), retry.id());
        assertEquals(1, messageRepository.findGroupHistoryAfter(
                bob.userId(), group.groupId(), 0).size());

        ResponseStatusException forbidden = assertThrows(
                ResponseStatusException.class,
                () -> messageRepository.findGroupHistoryAfter(999999, group.groupId(), 0));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());
    }
}
