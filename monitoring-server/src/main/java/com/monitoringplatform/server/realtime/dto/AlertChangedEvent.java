package com.monitoringplatform.server.realtime.dto;

import com.monitoringplatform.server.domain.AlertSeverity;
import com.monitoringplatform.server.domain.AlertStatus;
import com.monitoringplatform.server.domain.AlertType;
import java.time.Instant;
import java.util.UUID;

public record AlertChangedEvent(
        String eventType,
        UUID alertId,
        UUID serverId,
        AlertType alertType,
        AlertSeverity severity,
        AlertStatus status,
        String message,
        Instant createdAt,
        Instant resolvedAt,
        Instant occurredAt
) {
}
