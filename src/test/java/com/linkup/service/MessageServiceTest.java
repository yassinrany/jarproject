package com.linkup.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.jdbc.core.JdbcTemplate;

import com.linkup.model.SendRequest;
import com.linkup.messages.MessageRepository;
import com.linkup.groups.GroupService;
import com.linkup.monitoring.MetricsService;

class MessageServiceTest {

    private MessageService messageService;
    private JdbcTemplate jdbcTemplate;
    private GroupService groupService;
    private MetricsService metricsService;

    @BeforeEach
    void setUp() {

        jdbcTemplate = mock(JdbcTemplate.class);
        groupService = mock(GroupService.class);
        metricsService = mock(MetricsService.class);

        MessageRepository messageRepository =
                new MessageRepository(
                        jdbcTemplate,
                        groupService,
                        metricsService);

        messageService = new MessageService(messageRepository);
    }

    // Helper method to create a valid private message request
    private SendRequest createValidRequest() {

        SendRequest request = new SendRequest();

        request.setClientMessageId(
                "550e8400-e29b-41d4-a716-446655440000");

        request.setRecipientId("2");
        request.setGroupId(null);
        request.setContent("Hello!");

        return request;
    }

    // Test 1: Reject missing user ID
    @Test
    void shouldRejectMissingUserId() {

        SendRequest request = createValidRequest();

        assertThrows(
                IllegalArgumentException.class,
                () -> messageService.send(null, request));

        verifyNoInteractions(jdbcTemplate);
    }

    // Test 2: Reject missing message request
    @Test
    void shouldRejectMissingRequest() {

        assertThrows(
                IllegalArgumentException.class,
                () -> messageService.send("1", null));

        verifyNoInteractions(jdbcTemplate);
    }

    // Test 3: Reject invalid client message UUID
    @Test
    void shouldRejectInvalidClientMessageId() {

        SendRequest request = createValidRequest();
        request.setClientMessageId("invalid-id");

        assertThrows(
                IllegalArgumentException.class,
                () -> messageService.send("1", request));

        verifyNoInteractions(jdbcTemplate);
    }

    // Test 4: Reject messages without a recipient or group
    @Test
    void shouldRejectMissingRecipientAndGroup() {

        SendRequest request = createValidRequest();

        request.setRecipientId(null);
        request.setGroupId(null);

        assertThrows(
                IllegalArgumentException.class,
                () -> messageService.send("1", request));

        verifyNoInteractions(jdbcTemplate);
    }

    // Test 5: Reject messages containing both recipient and group
    @Test
    void shouldRejectBothRecipientAndGroup() {

        SendRequest request = createValidRequest();
        request.setGroupId("10");

        assertThrows(
                IllegalArgumentException.class,
                () -> messageService.send("1", request));

        verifyNoInteractions(jdbcTemplate);
    }

    // Test 6: Reject empty message content
    @Test
    void shouldRejectEmptyContent() {

        SendRequest request = createValidRequest();
        request.setContent("   ");

        assertThrows(
                IllegalArgumentException.class,
                () -> messageService.send("1", request));

        verifyNoInteractions(jdbcTemplate);
    }

    // Test 7: Reject content longer than 4000 characters
    @Test
    void shouldRejectContentLongerThan4000Characters() {

        SendRequest request = createValidRequest();
        request.setContent("A".repeat(4001));

        assertThrows(
                IllegalArgumentException.class,
                () -> messageService.send("1", request));

        verifyNoInteractions(jdbcTemplate);
    }

    // Test 8: Reject private messages sent to yourself
    @Test
    void shouldRejectSendingPrivateMessageToYourself() {

        SendRequest request = createValidRequest();
        request.setRecipientId("1");

        // Simulate an existing registered user
        when(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM Users WHERE user_id = ?",
                Integer.class,
                1L))
                .thenReturn(1);

        assertThrows(
                IllegalArgumentException.class,
                () -> messageService.send("1", request));
    }
}
