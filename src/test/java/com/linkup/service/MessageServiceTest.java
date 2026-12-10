package com.linkup.service;

import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.linkup.model.SendRequest;

class MessageServiceTest {

    private MessageService messageService;

    @BeforeEach
    void setUp() {
        // These validation tests do not need a real database.
        messageService = new MessageService(null);
    }

    // Helper method to create a valid private message request
    private SendRequest createValidRequest() {
        SendRequest request = new SendRequest();

        request.setClientMessageId(
            "550e8400-e29b-41d4-a716-446655440000"
        );
        request.setRecipientId("2");
        request.setGroupId(null);
        request.setContent("Hello!");

        return request;
    }

    @Test
    void shouldRejectMissingUserId() {
        SendRequest request = createValidRequest();

        assertThrows(
            IllegalArgumentException.class,
            () -> messageService.send(null, request)
        );
    }

    @Test
    void shouldRejectMissingRequest() {
        assertThrows(
            IllegalArgumentException.class,
            () -> messageService.send("1", null)
        );
    }

    @Test
    void shouldRejectInvalidClientMessageId() {
        SendRequest request = createValidRequest();
        request.setClientMessageId("invalid-id");

        assertThrows(
            IllegalArgumentException.class,
            () -> messageService.send("1", request)
        );
    }

    @Test
    void shouldRejectMissingRecipientAndGroup() {
        SendRequest request = createValidRequest();
        request.setRecipientId(null);
        request.setGroupId(null);

        assertThrows(
            IllegalArgumentException.class,
            () -> messageService.send("1", request)
        );
    }

    @Test
    void shouldRejectBothRecipientAndGroup() {
        SendRequest request = createValidRequest();
        request.setGroupId("10");

        assertThrows(
            IllegalArgumentException.class,
            () -> messageService.send("1", request)
        );
    }

    @Test
    void shouldRejectEmptyContent() {
        SendRequest request = createValidRequest();
        request.setContent("   ");

        assertThrows(
            IllegalArgumentException.class,
            () -> messageService.send("1", request)
        );
    }

    @Test
    void shouldRejectContentLongerThan4000Characters() {
        SendRequest request = createValidRequest();
        request.setContent("A".repeat(4001));

        assertThrows(
            IllegalArgumentException.class,
            () -> messageService.send("1", request)
        );
    }

    @Test
    void shouldRejectSendingPrivateMessageToYourself() {
        SendRequest request = createValidRequest();
        request.setRecipientId("1");

        assertThrows(
            IllegalArgumentException.class,
            () -> messageService.send("1", request)
        );
    }
}
