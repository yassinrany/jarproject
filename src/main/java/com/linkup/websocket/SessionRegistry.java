
package com.linkup.websocket;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;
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

    // Return a snapshot of registered sessions
    public Collection<WebSocketSession> getAllSessions() {
        return List.copyOf(sessions.values());
    }

    // Return the number of registered sessions
    public int getActiveSessionCount() {
        return sessions.size();
    }
}
