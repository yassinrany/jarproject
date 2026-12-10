package com.linkup.websocket;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.linkup.auth.AuthController;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

@Component
public class SessionRegistry {

    private final Map<String, WebSocketSession> sessions =
            new ConcurrentHashMap<>();

    // Register a newly connected client
    public void addSession(WebSocketSession session) {

        WebSocketSession safeSession =
                new ConcurrentWebSocketSessionDecorator(
                        session, 10000, 65536);

        sessions.put(session.getId(), safeSession);
    }

    // Remove a disconnected client
    public void removeSession(String sessionId) {
        sessions.remove(sessionId);
    }

    // Retrieve a specific session
    public WebSocketSession getSession(String sessionId) {
        return sessions.get(sessionId);
    }

    // Return all registered sessions
    public Collection<WebSocketSession> getAllSessions() {
        return List.copyOf(sessions.values());
    }

    // Retrieve all active sessions belonging to a specific user
    public List<WebSocketSession> getSessionsForUser(String userId) {

        return sessions.values()
                .stream()
                .filter(WebSocketSession::isOpen)
                .filter(session -> userId.equals(
                        session.getAttributes().get(
                                AuthController.SESSION_USER_ID)))
                .toList();
    }

    // Retrieve the authenticated user ID
    public String getUserId(WebSocketSession session) {

        Object userId = session.getAttributes()
                .get(AuthController.SESSION_USER_ID);

        return userId == null
                ? null
                : String.valueOf(userId);
    }

    // Close WebSocket connections associated with a login session
    public void closeSessionsForHttpSession(String httpSessionId) {

        if (httpSessionId == null) {
            return;
        }

        for (WebSocketSession session : getAllSessions()) {

            Object storedSessionId = session.getAttributes()
                    .get("httpSessionId");

            if (httpSessionId.equals(storedSessionId)) {

                removeSession(session.getId());

                try {
                    if (session.isOpen()) {
                        session.close(CloseStatus.NORMAL);
                    }
                } catch (Exception e) {
                    System.out.println(
                            "Error closing session: "
                            + session.getId());
                }
            }
        }
    }

    // Return the number of registered sessions
    public int getActiveSessionCount() {
        return sessions.size();
    }
}
