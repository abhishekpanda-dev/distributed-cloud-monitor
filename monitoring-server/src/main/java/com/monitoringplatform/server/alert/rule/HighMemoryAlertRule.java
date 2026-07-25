package com.monitoringplatform.server.alert.rule;

import com.monitoringplatform.server.domain.AlertSeverity;
import com.monitoringplatform.server.domain.AlertType;
import com.monitoringplatform.server.heartbeat.dto.HeartbeatRequest;
import org.springframework.stereotype.Component;

/**
 * Opens a high-memory alert when memory usage is strictly greater than 90 percent.
 */
@Component
public final class HighMemoryAlertRule implements MetricAlertRule {
    private static final double THRESHOLD = 90.0;

    @Override
    public AlertType alertType() {
        return AlertType.HIGH_MEMORY;
    }

    @Override
    public AlertSeverity severity() {
        return AlertSeverity.WARNING;
    }

    @Override
    public boolean isUnhealthy(HeartbeatRequest heartbeat) {
        return heartbeat.memoryUsage() > THRESHOLD;
    }

    @Override
    public String message(HeartbeatRequest heartbeat) {
        return "Memory usage is %.2f%% (threshold: %.0f%%)"
                .formatted(heartbeat.memoryUsage(), THRESHOLD);
    }
}
