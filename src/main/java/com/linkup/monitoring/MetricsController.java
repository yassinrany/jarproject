
package com.linkup.monitoring;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MetricsController {

    private final MetricsService metricsService;

    public MetricsController(MetricsService metricsService) {
        this.metricsService = metricsService;
    }

    @GetMapping("/api/metrics")
    public Map<String, Object> getMetrics() {

        Map<String, Object> metrics = new LinkedHashMap<>();

        metrics.put("activeConnections",
                metricsService.getActiveConnections());

        metrics.put("receivedFrames",
                metricsService.getReceivedFrames());

        metrics.put("acceptedMessages",
                metricsService.getAcceptedMessages());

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
        return metrics;
    }
}
