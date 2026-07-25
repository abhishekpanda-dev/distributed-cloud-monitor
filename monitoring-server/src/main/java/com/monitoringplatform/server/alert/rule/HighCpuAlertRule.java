package com.monitoringplatform.server.alert.rule;

import com.monitoringplatform.server.domain.AlertSeverity;
import com.monitoringplatform.server.domain.AlertType;
import com.monitoringplatform.server.heartbeat.dto.HeartbeatRequest;
import org.springframework.stereotype.Component;

/**
 * Opens a high-CPU alert when CPU usage is strictly greater than 90 percent.
 */
@Component
public final class HighCpuAlertRule implements MetricAlertRule {
    private static final double THRESHOLD = 90.0;

    @Override
    public AlertType alertType() {
        return AlertType.HIGH_CPU;
    }

    @Override
    public AlertSeverity severity() {
        return AlertSeverity.WARNING;
    }

    @Override
    public boolean isUnhealthy(HeartbeatRequest heartbeat) {
        return heartbeat.cpuUsage() > THRESHOLD;
    }

    @Override
    public String message(HeartbeatRequest heartbeat) {
        return "CPU usage is %.2f%% (threshold: %.0f%%)"
                .formatted(heartbeat.cpuUsage(), THRESHOLD);
    }
}
