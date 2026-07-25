package com.monitoringplatform.server.heartbeat.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record HeartbeatRequest(
        @NotBlank(message = "hostname is required")
        @Size(max = 255, message = "hostname must not exceed 255 characters")
        String hostname,

        @NotBlank(message = "osName is required")
        @Size(max = 255, message = "osName must not exceed 255 characters")
        String osName,

        @NotNull(message = "cpuUsage is required")
        @DecimalMin(value = "0.0", message = "cpuUsage must be between 0 and 100")
        @DecimalMax(value = "100.0", message = "cpuUsage must be between 0 and 100")
        Double cpuUsage,

        @NotNull(message = "memoryUsage is required")
        @DecimalMin(value = "0.0", message = "memoryUsage must be between 0 and 100")
        @DecimalMax(value = "100.0", message = "memoryUsage must be between 0 and 100")
        Double memoryUsage,

        @NotNull(message = "diskUsage is required")
        @DecimalMin(value = "0.0", message = "diskUsage must be between 0 and 100")
        @DecimalMax(value = "100.0", message = "diskUsage must be between 0 and 100")
        Double diskUsage,

        @NotNull(message = "recordedAt is required")
        Instant recordedAt
) {
}
