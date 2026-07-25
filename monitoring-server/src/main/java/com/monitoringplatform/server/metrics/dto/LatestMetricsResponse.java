package com.monitoringplatform.server.metrics.dto;

import com.monitoringplatform.server.domain.Heartbeat;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable latest-heartbeat metrics returned by the API and stored in Redis.
 */
public record LatestMetricsResponse(
        UUID heartbeatId,
        UUID serverId,
        double cpuUsage,
        double memoryUsage,
        double diskUsage,
        Instant recordedAt,
        Instant receivedAt
) {
    public static LatestMetricsResponse from(Heartbeat heartbeat) {
        return new LatestMetricsResponse(
                heartbeat.getId(),
                heartbeat.getServer().getId(),
                heartbeat.getCpuUsage(),
                heartbeat.getMemoryUsage(),
                heartbeat.getDiskUsage(),
                heartbeat.getRecordedAt(),
                heartbeat.getReceivedAt()
        );
    }
}
