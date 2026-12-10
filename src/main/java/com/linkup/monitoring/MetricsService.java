
package com.linkup.monitoring;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Service;

import com.linkup.websocket.SessionRegistry;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
@Service
public class MetricsService {

    private final SessionRegistry sessionRegistry;
    private final Map<String, Long> recentHttpUsers =
        new ConcurrentHashMap<>();

private static final long HTTP_ACTIVE_NANOS =
        5_000_000_000L;

    private final AtomicLong receivedFrames =
            new AtomicLong(0);

    private final AtomicLong acceptedMessages =
            new AtomicLong(0);

    private final AtomicLong duplicateMessages =
            new AtomicLong(0);

    private final long startTime = System.nanoTime();

    // Sliding window of 10 seconds
    private static final long WINDOW_SECONDS = 10;

    private static final long WINDOW_NANOS =
            WINDOW_SECONDS * 1_000_000_000L;

    private final Deque<Long> recentFrames =
            new ArrayDeque<>();

    private final Deque<Long> recentAcceptedMessages =
            new ArrayDeque<>();

    public MetricsService(SessionRegistry sessionRegistry) {
        this.sessionRegistry = sessionRegistry;
    }

    // Record an incoming WebSocket text frame
    public synchronized void recordReceivedFrame() {

        long now = System.nanoTime();

        receivedFrames.incrementAndGet();
        recentFrames.addLast(now);

        removeExpiredEntries(recentFrames, now);
    }

    // Record a successfully stored new message
    public synchronized void recordAcceptedMessage() {

        long now = System.nanoTime();

        acceptedMessages.incrementAndGet();
        recentAcceptedMessages.addLast(now);

        removeExpiredEntries(recentAcceptedMessages, now);
    }

    // Record a detected duplicate
    public void recordDuplicateMessage() {
        duplicateMessages.incrementAndGet();
    }

    // Remove timestamps outside the sampling window
    private void removeExpiredEntries(
            Deque<Long> timestamps, long now) {

        while (!timestamps.isEmpty()
                && now - timestamps.peekFirst() >= WINDOW_NANOS) {

            timestamps.removeFirst();
        }
    }

    public synchronized double getRecentFramesPerSecond() {

        removeExpiredEntries(recentFrames, System.nanoTime());

        return recentFrames.size() / (double) WINDOW_SECONDS;
    }

    public synchronized double getMessagesPerSecond() {

        removeExpiredEntries(
                recentAcceptedMessages, System.nanoTime());

        return recentAcceptedMessages.size()
                / (double) WINDOW_SECONDS;
    }

    public long getSamplingWindowSeconds() {
        return WINDOW_SECONDS;
    }

    public int getActiveConnections() {
        return sessionRegistry.getActiveSessionCount();
    }

    public long getReceivedFrames() {
        return receivedFrames.get();
    }

    public long getAcceptedMessages() {
        return acceptedMessages.get();
    }

    public long getDuplicateMessages() {
        return duplicateMessages.get();
    }

    public long getUptimeSeconds() {

        return (System.nanoTime() - startTime)
                / 1_000_000_000L;
    }

    public double getAverageFramesPerSecond() {

        double elapsedSeconds =
                (System.nanoTime() - startTime)
                / 1_000_000_000.0;

        if (elapsedSeconds <= 0) {
            return 0.0;
        }

        return receivedFrames.get() / elapsedSeconds;
    }
// Record activity from an authenticated HTTP user
public void recordHttpUser(String userId) {

    if (userId != null && !userId.isBlank()) {
        recentHttpUsers.put(userId, System.nanoTime());
    }
}

// Count distinct HTTP users active in the last five seconds
public int getHttpUsers() {

    long now = System.nanoTime();

    recentHttpUsers.entrySet().removeIf(
            entry -> now - entry.getValue()
                    >= HTTP_ACTIVE_NANOS);

    return recentHttpUsers.size();
}}
