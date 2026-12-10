package com.linkup.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.linkup.auth.AuthController;
import com.linkup.exception.MessageAccessException;
import com.linkup.model.Message;
import com.linkup.model.SendRequest;
import com.linkup.service.MessageService;
import com.linkup.websocket.ChatHandler;
import com.linkup.monitoring.MetricsService;

import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/api/messages")
public class MessageController {

    private final MessageService messageService;
    private final ChatHandler chatHandler;
    private final MetricsService metricsService;

    public MessageController(
            MessageService messageService,
            ChatHandler chatHandler,
            MetricsService metricsService) {

        this.messageService = messageService;
        this.chatHandler = chatHandler;
        this.metricsService = metricsService;
    }

    // Send a message through HTTP
    @PostMapping
    public ResponseEntity<?> sendMessage(
            @RequestBody SendRequest request,
            HttpSession session) {

        Object authenticatedUser =
                session.getAttribute(AuthController.SESSION_USER_ID);

        if (authenticatedUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Authentication required"));
        }

        String userId = String.valueOf(authenticatedUser);

        metricsService.recordHttpUser(userId);

        try {
            // Store the message in the shared database
            Message message = messageService.send(userId, request);

            // Push the stored message to authorized WebSocket clients
            chatHandler.broadcastStoredMessage(message);

            return ResponseEntity.ok(message);

        } catch (MessageAccessException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", e.getMessage()));

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    // Retrieve messages through HTTP polling
    @GetMapping
    public ResponseEntity<?> getMessages(
            @RequestParam(defaultValue = "0") int after,
            HttpSession session) {

        Object authenticatedUser =
                session.getAttribute(AuthController.SESSION_USER_ID);

        if (authenticatedUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Authentication required"));
        }

        String userId = String.valueOf(authenticatedUser);

        metricsService.recordHttpUser(userId);

        try {
            List<Message> messages =
                    messageService.sync(userId, after);

            return ResponseEntity.ok(messages);

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        }
    }
}
