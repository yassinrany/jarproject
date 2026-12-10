
package com.linkup.monitoring;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.linkup.websocket.SessionRegistry;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MetricsServiceTest {

    private SessionRegistry registry;
    private MetricsService metricsService;

    @BeforeEach
    void setUp() {
        registry = mock(SessionRegistry.class);
        metricsService = new MetricsService(registry);
    }

    @Test
    void testInitialCounters() {
        assertEquals(0, metricsService.getReceivedFrames());
        assertEquals(0, metricsService.getAcceptedMessages());
        assertEquals(0, metricsService.getDuplicateMessages());
    }

    @Test
    void testReceivedFrames() {
        metricsService.recordReceivedFrame();
        metricsService.recordReceivedFrame();
        metricsService.recordReceivedFrame();

        assertEquals(3, metricsService.getReceivedFrames());
    }

    @Test
    void testAcceptedMessages() {
        metricsService.recordAcceptedMessage();
        metricsService.recordAcceptedMessage();

        assertEquals(2, metricsService.getAcceptedMessages());
    }

    @Test
    void testDuplicateMessages() {
        metricsService.recordDuplicateMessage();

        assertEquals(1, metricsService.getDuplicateMessages());
    }

    @Test
    void testActiveConnections() {
        when(registry.getActiveSessionCount()).thenReturn(4);

        assertEquals(4, metricsService.getActiveConnections());
    }

    @Test
    void testRecentFrameRate() {
        for (int i = 0; i < 20; i++) {
            metricsService.recordReceivedFrame();
        }

        assertEquals(2.0,
                metricsService.getRecentFramesPerSecond(),
                0.001);
    }

    @Test
    void testMessagesPerSecond() {
        for (int i = 0; i < 10; i++) {
            metricsService.recordAcceptedMessage();
        }

        assertEquals(1.0,
                metricsService.getMessagesPerSecond(),
                0.001);
    }

    @Test
    void testSamplingWindow() {
        assertEquals(10,
                metricsService.getSamplingWindowSeconds());
    }
}
