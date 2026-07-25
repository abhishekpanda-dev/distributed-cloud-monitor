package com.monitoringplatform.agent;

import java.time.Instant;

public record HeartbeatPayload(
        String hostname,
        String osName,
        double cpuUsage,
        double memoryUsage,
        double diskUsage,
        Instant recordedAt
) {
}
