
package com.linkup.websocket;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.WebSocketSession;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SessionRegistryTest {

    private SessionRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new SessionRegistry();
    }

    @Test
    void testAddSession() {

        WebSocketSession session =
                mock(WebSocketSession.class);

        when(session.getId()).thenReturn("client1");

        registry.addSession(session);

        assertEquals(1, registry.getActiveSessionCount());
        assertNotNull(registry.getSession("client1"));
    }

    @Test
    void testMultipleSessions() {

        WebSocketSession client1 =
                mock(WebSocketSession.class);

        WebSocketSession client2 =
                mock(WebSocketSession.class);

        when(client1.getId()).thenReturn("client1");
        when(client2.getId()).thenReturn("client2");

        registry.addSession(client1);
        registry.addSession(client2);

        assertEquals(2, registry.getActiveSessionCount());
    }

    @Test
    void testRemoveSession() {

        WebSocketSession session =
                mock(WebSocketSession.class);

        when(session.getId()).thenReturn("client1");

        registry.addSession(session);
        registry.removeSession("client1");

        assertEquals(0, registry.getActiveSessionCount());
        assertNull(registry.getSession("client1"));
    }

    @Test
    void testDisconnectDoesNotRemoveOtherClients() {

        WebSocketSession client1 =
                mock(WebSocketSession.class);

        WebSocketSession client2 =
                mock(WebSocketSession.class);

        when(client1.getId()).thenReturn("client1");
        when(client2.getId()).thenReturn("client2");

        registry.addSession(client1);
        registry.addSession(client2);

        registry.removeSession("client1");

        assertEquals(1, registry.getActiveSessionCount());
        assertNull(registry.getSession("client1"));
        assertNotNull(registry.getSession("client2"));
    }
}
