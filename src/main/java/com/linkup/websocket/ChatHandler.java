
package com.linkup.websocket;
import com.linkup.monitoring.MetricsService;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
public class ChatHandler extends TextWebSocketHandler {

	private final SessionRegistry sessionRegistry;
	private final MetricsService metricsService;

    // Constructor injection
	public ChatHandler(SessionRegistry sessionRegistry,
            MetricsService metricsService) {

this.sessionRegistry = sessionRegistry;
this.metricsService = metricsService;
}
    

    // Register newly connected clients
    @Override
    public void afterConnectionEstablished(
            WebSocketSession session) {

        sessionRegistry.addSession(session);

        System.out.println("Client connected: " + session.getId());
        printActiveSessions();
    }

    // Broadcast incoming messages to connected clients
    @Override
    protected void handleTextMessage(
            WebSocketSession session,
            TextMessage message) {
    	metricsService.recordReceivedFrame();
        String content = message.getPayload();

        System.out.println("Received from "
                + session.getId() + ": " + content);

        TextMessage outgoingMessage = new TextMessage(
                "Client " + session.getId() + ": " + content);

        for (WebSocketSession client :
                sessionRegistry.getAllSessions()) {

            if (!client.isOpen()) {
                sessionRegistry.removeSession(client.getId());
                continue;
            }

            try {
                client.sendMessage(outgoingMessage);

            } catch (Exception e) {
                System.out.println("Failed to send to: "
                        + client.getId());

                disconnectClient(client);
            }
        }
    }

    // Remove disconnected clients
    @Override
    public void afterConnectionClosed(
            WebSocketSession session,
            CloseStatus status) {

        sessionRegistry.removeSession(session.getId());

        System.out.println("Client disconnected: "
                + session.getId());

        printActiveSessions();
    }

    // Handle transport errors without stopping the server
    @Override
    public void handleTransportError(
            WebSocketSession session,
            Throwable exception) {

        System.out.println("Transport error: "
                + session.getId());

        disconnectClient(session);
    }

    // Remove and close a problematic connection
    private void disconnectClient(WebSocketSession session) {

        sessionRegistry.removeSession(session.getId());

        try {
            if (session.isOpen()) {
                session.close(CloseStatus.SERVER_ERROR);
            }
        } catch (Exception e) {
            System.out.println("Error closing session: "
                    + session.getId());
        }
    }

    // Display the current number of registered sessions
    private void printActiveSessions() {
        System.out.println("Active sessions: "
                + sessionRegistry.getActiveSessionCount());
    }
}
