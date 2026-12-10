package com.linkup.websocket;

import java.util.List;
import java.util.Map;

import com.linkup.model.Message;
import com.linkup.model.SendRequest;
import com.linkup.service.MessageService;
import com.linkup.monitoring.MetricsService;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
public class ChatHandler extends TextWebSocketHandler {

    private final SessionRegistry sessionRegistry;
    private final MetricsService metricsService;
    private final MessageService messageService;
    private final ObjectMapper objectMapper;

    public ChatHandler(
            SessionRegistry sessionRegistry,
            MetricsService metricsService,
            MessageService messageService,
            ObjectMapper objectMapper) {

        this.sessionRegistry = sessionRegistry;
        this.metricsService = metricsService;
        this.messageService = messageService;
        this.objectMapper = objectMapper;
    }

    // Register authenticated clients
    @Override
    public void afterConnectionEstablished(
            WebSocketSession session) throws Exception {

        String userId = sessionRegistry.getUserId(session);

        if (userId == null) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        sessionRegistry.addSession(session);

        System.out.println("User connected: " + userId);
        printActiveSessions();
    }

    // Process incoming JSON frames
    @Override
    protected void handleTextMessage(
            WebSocketSession session,
            TextMessage message) {

        metricsService.recordReceivedFrame();

        String userId = sessionRegistry.getUserId(session);

        if (userId == null) {
            disconnectClient(session);
            return;
        }

        try {
            JsonNode frame = objectMapper.readTree(
                    message.getPayload());

            String type = frame.path("type").asString();

            switch (type) {

                case "send" -> handleSend(
                        session, userId, frame);

                case "sync" -> handleSync(
                        session, userId, frame);

                default -> sendError(
                        session, "Unknown message type");
            }

        } catch (Exception e) {

            String error = e.getMessage();

            sendError(session,
                    error == null
                            ? "Message processing failed"
                            : error);
        }
    }

    // Store the message before acknowledging it
    private void handleSend(
            WebSocketSession session,
            String userId,
            JsonNode frame) throws Exception {

        JsonNode payload = frame.get("payload");

        if (payload == null || !payload.isObject()) {
            throw new IllegalArgumentException(
                    "Message payload is required");
        }

        SendRequest request = objectMapper.treeToValue(
                payload, SendRequest.class);

        Message storedMessage =
                messageService.send(userId, request);

        sendFrame(session, Map.of(
                "type", "ack",
                "payload", Map.of(
                        "clientMessageId",
                        storedMessage.getClientMessageId(),
                        "id",
                        storedMessage.getId()
                )
        ));

        broadcastStoredMessage(storedMessage);
    }

    // Retrieve missed messages after reconnecting
    private void handleSync(
            WebSocketSession session,
            String userId,
            JsonNode frame) throws Exception {

        JsonNode cursor = frame.get("after");

        int after = 0;

        if (cursor != null) {

            if (!cursor.isIntegralNumber()
                    || !cursor.canConvertToInt()
                    || cursor.asInt() < 0) {

                throw new IllegalArgumentException(
                        "Invalid synchronization cursor");
            }

            after = cursor.asInt();
        }

        List<Message> messages =
                messageService.sync(userId, after);

        sendFrame(session, Map.of(
                "type", "syncResult",
                "payload", messages
        ));
    }

    // Deliver a stored message only to authorized users
    public void broadcastStoredMessage(Message message) {

        for (WebSocketSession client :
                sessionRegistry.getAllSessions()) {

            if (!client.isOpen()) {
                sessionRegistry.removeSession(client.getId());
                continue;
            }

            String clientUserId =
                    sessionRegistry.getUserId(client);

            if (clientUserId == null) {
                continue;
            }

            try {

                boolean authorized;

                if (message.getGroupId() == null) {

                    authorized =
                            clientUserId.equals(
                                    message.getSenderId())
                            || clientUserId.equals(
                                    message.getRecipientId());

                } else {

                    authorized = messageService
                            .sync(clientUserId,
                                    message.getId() - 1)
                            .stream()
                            .anyMatch(m ->
                                    m.getId() == message.getId());
                }

                if (authorized) {

                    sendFrame(client, Map.of(
                            "type", "message",
                            "payload", message
                    ));
                }

            } catch (Exception e) {

                System.out.println(
                        "Delivery failed for session: "
                        + client.getId());
            }
        }
    }

    // Send JSON using the thread-safe registered socket
    private void sendFrame(
            WebSocketSession session,
            Object frame) throws Exception {

        WebSocketSession safeSession =
                sessionRegistry.getSession(session.getId());

        if (safeSession == null || !safeSession.isOpen()) {
            return;
        }

        String json = objectMapper.writeValueAsString(frame);

        try {
            safeSession.sendMessage(new TextMessage(json));
        } catch (Exception e) {
            disconnectClient(safeSession);
            throw e;
        }
    }

    // Return a readable protocol error
    private void sendError(
            WebSocketSession session,
            String error) {

        try {
            sendFrame(session, Map.of(
                    "type", "error",
                    "message", error
            ));
        } catch (Exception e) {
            disconnectClient(session);
        }
    }

    @Override
    public void afterConnectionClosed(
            WebSocketSession session,
            CloseStatus status) {

        sessionRegistry.removeSession(session.getId());

        System.out.println(
                "Client disconnected: " + session.getId());

        printActiveSessions();
    }

    @Override
    public void handleTransportError(
            WebSocketSession session,
            Throwable exception) {

        disconnectClient(session);
    }

    private void disconnectClient(WebSocketSession session) {

        sessionRegistry.removeSession(session.getId());

        try {
            if (session.isOpen()) {
                session.close(CloseStatus.SERVER_ERROR);
            }
        } catch (Exception e) {
            System.out.println(
                    "Error closing session: "
                    + session.getId());
        }
    }

    private void printActiveSessions() {

        System.out.println(
                "Active sessions: "
                + sessionRegistry.getActiveSessionCount());
    }
}
