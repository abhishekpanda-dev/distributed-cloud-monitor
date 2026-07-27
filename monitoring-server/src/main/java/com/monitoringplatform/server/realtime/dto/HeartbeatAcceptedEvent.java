package com.monitoringplatform.server.realtime.dto;

import java.time.Instant;
import java.util.UUID;

public record HeartbeatAcceptedEvent(
        String eventType,
        UUID heartbeatId,
        UUID serverId,
        String hostname,
        double cpuUsage,
        double memoryUsage,
        double diskUsage,
        Instant recordedAt,
        Instant receivedAt
) {
}
