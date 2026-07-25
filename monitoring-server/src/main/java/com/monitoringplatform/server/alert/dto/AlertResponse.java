package com.monitoringplatform.server.alert.dto;

import com.monitoringplatform.server.domain.Alert;
import com.monitoringplatform.server.domain.AlertSeverity;
import com.monitoringplatform.server.domain.AlertStatus;
import com.monitoringplatform.server.domain.AlertType;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable public representation of a persisted alert.
 */
public record AlertResponse(
        UUID id,
        UUID serverId,
        AlertType alertType,
        AlertSeverity severity,
        AlertStatus status,
        String message,
        Instant createdAt,
        Instant resolvedAt
) {
    public static AlertResponse from(Alert alert) {
        return new AlertResponse(
                alert.getId(),
                alert.getServer().getId(),
                alert.getType(),
                alert.getSeverity(),
                alert.getStatus(),
                alert.getMessage(),
                alert.getCreatedAt(),
                alert.getResolvedAt()
        );
    }
}
