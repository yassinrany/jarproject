package com.linkup.monitoring;

import java.util.LinkedHashMap;
import java.util.Map;

import com.linkup.auth.AuthController;

import jakarta.servlet.http.HttpSession;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MetricsController {

    private final MetricsService metricsService;

    public MetricsController(MetricsService metricsService) {
        this.metricsService = metricsService;
    }

    @GetMapping("/api/metrics")
    public ResponseEntity<?> getMetrics(HttpSession session) {

        if (session.getAttribute(
                AuthController.SESSION_USER_ID) == null) {

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Authentication required"));
        }

        Map<String, Object> metrics = new LinkedHashMap<>();
metrics.put("httpUsers",
        metricsService.getHttpUsers());
        metrics.put("activeSockets",
                metricsService.getActiveConnections());

        metrics.put("activeConnections",
                metricsService.getActiveConnections());

        metrics.put("receivedFrames",
                metricsService.getReceivedFrames());

        metrics.put("acceptedMessages",
                metricsService.getAcceptedMessages());

        metrics.put("duplicateRetries",
                metricsService.getDuplicateMessages());

        metrics.put("duplicateMessages",
                metricsService.getDuplicateMessages());

        metrics.put("averageFramesPerSecond",
                metricsService.getAverageFramesPerSecond());

        metrics.put("uptimeSeconds",
                metricsService.getUptimeSeconds());

        metrics.put("recentFramesPerSecond",
                metricsService.getRecentFramesPerSecond());

        metrics.put("messagesPerSecond",
                metricsService.getMessagesPerSecond());

        metrics.put("samplingWindowSeconds",
                metricsService.getSamplingWindowSeconds());

        return ResponseEntity.ok(metrics);
    }
}
