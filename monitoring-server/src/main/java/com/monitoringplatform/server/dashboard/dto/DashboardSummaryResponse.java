package com.monitoringplatform.server.dashboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Current platform-wide monitoring totals")
public record DashboardSummaryResponse(
        long totalServers,
        long upServers,
        long downServers,
        long activeAlerts
) {
}
