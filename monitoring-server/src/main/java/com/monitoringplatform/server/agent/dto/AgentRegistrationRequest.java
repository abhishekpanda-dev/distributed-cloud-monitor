package com.monitoringplatform.server.agent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AgentRegistrationRequest(
        @NotBlank(message = "hostname is required")
        @Size(max = 255, message = "hostname must not exceed 255 characters")
        String hostname,

        @NotBlank(message = "ipAddress is required")
        @Size(max = 45, message = "ipAddress must not exceed 45 characters")
        String ipAddress,

        @NotBlank(message = "osName is required")
        @Size(max = 255, message = "osName must not exceed 255 characters")
        String osName
) {
}
