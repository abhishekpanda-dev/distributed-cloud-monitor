package com.monitoringplatform.agent;

public record SystemMetrics(
        String osName,
        double cpuUsage,
        double memoryUsage,
        double diskUsage
) {
}
