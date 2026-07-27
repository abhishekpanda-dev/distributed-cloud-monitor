package com.monitoringplatform.server.metrics.dto;

import com.monitoringplatform.server.domain.Heartbeat;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(description = "One historical server metrics sample")
public record MetricsHistoryResponse(
        UUID id,
        UUID serverId,
        double cpuUsage,
        double memoryUsage,
        double diskUsage,
        Instant recordedAt,
        Instant receivedAt
) {
    public static MetricsHistoryResponse from(Heartbeat heartbeat) {
        return new MetricsHistoryResponse(heartbeat.getId(), heartbeat.getServer().getId(),
                heartbeat.getCpuUsage(), heartbeat.getMemoryUsage(), heartbeat.getDiskUsage(),
                heartbeat.getRecordedAt(), heartbeat.getReceivedAt());
    }
}
