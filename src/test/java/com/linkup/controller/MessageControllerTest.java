package com.linkup.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.linkup.auth.AuthController;
import com.linkup.exception.MessageAccessException;
import com.linkup.model.Message;
import com.linkup.service.MessageService;
import com.linkup.websocket.ChatHandler;
import com.linkup.monitoring.MetricsService;

class MessageControllerTest {

    private MockMvc mockMvc;
    private MessageService messageService;
    private ChatHandler chatHandler;
    private MetricsService metricsService;

    @BeforeEach
    void setUp() {

        messageService = mock(MessageService.class);
        chatHandler = mock(ChatHandler.class);
        metricsService = mock(MetricsService.class);

        MessageController controller =
                new MessageController(
                        messageService,
                        chatHandler,
                        metricsService);

        mockMvc = MockMvcBuilders
                .standaloneSetup(controller)
                .build();
    }

    // Test 1: Unauthenticated users cannot retrieve messages
    @Test
    void shouldReturn401WhenUserIsNotLoggedIn() throws Exception {

        mockMvc.perform(get("/api/messages"))
                .andExpect(status().isUnauthorized());
    }

    // Test 2: Unauthenticated users cannot send messages
    @Test
    void shouldReturn401WhenSendingWithoutLogin() throws Exception {

        mockMvc.perform(post("/api/messages")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "clientMessageId": "550e8400-e29b-41d4-a716-446655440000",
                      "recipientId": "2",
                      "groupId": null,
                      "content": "Hello!"
                    }
                    """))
                .andExpect(status().isUnauthorized());
    }

    // Test 3: Valid requests can send messages
    @Test
    void shouldReturn200WhenMessageIsSent() throws Exception {

        Message message = new Message();
        message.setId(101);
        message.setSenderId("1");
        message.setRecipientId("2");
        message.setContent("Hello!");

        when(messageService.send(eq("1"), any()))
                .thenReturn(message);

        MockHttpSession session = new MockHttpSession();

        session.setAttribute(
                AuthController.SESSION_USER_ID, 1L);

        mockMvc.perform(post("/api/messages")
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "clientMessageId": "550e8400-e29b-41d4-a716-446655440000",
                      "recipientId": "2",
                      "groupId": null,
                      "content": "Hello!"
                    }
                    """))
                .andExpect(status().isOk());

        verify(chatHandler).broadcastStoredMessage(message);
        verify(metricsService).recordHttpUser("1");
    }

    // Test 4: Invalid messages return HTTP 400
    @Test
    void shouldReturn400ForInvalidMessage() throws Exception {

        when(messageService.send(eq("1"), any()))
                .thenThrow(new IllegalArgumentException(
                        "Invalid message request"));

        MockHttpSession session = new MockHttpSession();

        session.setAttribute(
                AuthController.SESSION_USER_ID, 1L);

        mockMvc.perform(post("/api/messages")
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "clientMessageId": "550e8400-e29b-41d4-a716-446655440000",
                      "recipientId": "2",
                      "groupId": null,
                      "content": "Hello!"
                    }
                    """))
                .andExpect(status().isBadRequest());
    }

    // Test 5: Unauthorized group access returns HTTP 403
    @Test
    void shouldReturn403ForUnauthorizedGroupAccess() throws Exception {

        when(messageService.send(eq("1"), any()))
                .thenThrow(new MessageAccessException(
                        "You are not a member of this group"));

        MockHttpSession session = new MockHttpSession();

        session.setAttribute(
                AuthController.SESSION_USER_ID, 1L);

        mockMvc.perform(post("/api/messages")
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "clientMessageId": "550e8400-e29b-41d4-a716-446655440001",
                      "recipientId": null,
                      "groupId": "10",
                      "content": "Hello group!"
                    }
                    """))
                .andExpect(status().isForbidden());
    }

    // Test 6: Authenticated users can retrieve messages
    @Test
    void shouldReturn200WhenRetrievingMessages() throws Exception {

        when(messageService.sync("1", 0))
                .thenReturn(List.of());

        MockHttpSession session = new MockHttpSession();

        session.setAttribute(
                AuthController.SESSION_USER_ID, 1L);

        mockMvc.perform(get("/api/messages")
                .session(session)
                .param("after", "0"))
                .andExpect(status().isOk());

        verify(metricsService).recordHttpUser("1");
    }
}
