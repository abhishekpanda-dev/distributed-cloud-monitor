package com.monitoringplatform.server.server.dto;

import com.monitoringplatform.server.domain.MonitoredServer;
import com.monitoringplatform.server.domain.ServerStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(description = "An actively monitored server")
public record ServerResponse(
        UUID id,
        String hostname,
        String ipAddress,
        String osName,
        ServerStatus status,
        Instant registeredAt,
        Instant lastHeartbeatAt
) {
    public static ServerResponse from(MonitoredServer server) {
        return new ServerResponse(server.getId(), server.getHostname(), server.getIpAddress(),
                server.getOsName(), server.getStatus(), server.getRegisteredAt(),
                server.getLastHeartbeatAt());
    }
}
