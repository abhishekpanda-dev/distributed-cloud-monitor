package com.monitoringplatform.server.realtime.dto;

import com.monitoringplatform.server.domain.ServerStatus;
import java.time.Instant;
import java.util.UUID;

public record ServerStatusChangedEvent(
        String eventType,
        UUID serverId,
        String hostname,
        ServerStatus previousStatus,
        ServerStatus status,
        Instant occurredAt
) {
}
