package com.monitoringplatform.server.heartbeat.dto;

import com.monitoringplatform.server.domain.ServerStatus;

import java.time.Instant;
import java.util.UUID;

public record HeartbeatResponse(
        UUID heartbeatId,
        UUID serverId,
        Instant receivedAt,
        ServerStatus serverStatus
) {
}
