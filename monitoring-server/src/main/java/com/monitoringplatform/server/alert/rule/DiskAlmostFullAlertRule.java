package com.monitoringplatform.server.alert.rule;

import com.monitoringplatform.server.domain.AlertSeverity;
import com.monitoringplatform.server.domain.AlertType;
import com.monitoringplatform.server.heartbeat.dto.HeartbeatRequest;
import org.springframework.stereotype.Component;

/**
 * Opens a disk-capacity alert when disk usage is strictly greater than 95 percent.
 */
@Component
public final class DiskAlmostFullAlertRule implements MetricAlertRule {
    private static final double THRESHOLD = 95.0;

    @Override
    public AlertType alertType() {
        return AlertType.DISK_ALMOST_FULL;
    }

    @Override
    public AlertSeverity severity() {
        return AlertSeverity.CRITICAL;
    }

    @Override
    public boolean isUnhealthy(HeartbeatRequest heartbeat) {
        return heartbeat.diskUsage() > THRESHOLD;
    }

    @Override
    public String message(HeartbeatRequest heartbeat) {
        return "Disk usage is %.2f%% (threshold: %.0f%%)"
                .formatted(heartbeat.diskUsage(), THRESHOLD);
    }
}
