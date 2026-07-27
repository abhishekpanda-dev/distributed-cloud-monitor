package com.monitoringplatform.server.dashboard;

import com.monitoringplatform.server.dashboard.dto.DashboardSummaryResponse;
import com.monitoringplatform.server.domain.AlertStatus;
import com.monitoringplatform.server.domain.ServerStatus;
import com.monitoringplatform.server.repository.AlertRepository;
import com.monitoringplatform.server.repository.MonitoredServerRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
@RequestMapping("/api/v1/dashboard")
@Tag(name = "Dashboard")
public class DashboardController {
    private final MonitoredServerRepository servers;
    private final AlertRepository alerts;

    public DashboardController(MonitoredServerRepository servers, AlertRepository alerts) {
        this.servers = servers;
        this.alerts = alerts;
    }

    @GetMapping("/summary")
    @Operation(summary = "Get current dashboard totals")
    public DashboardSummaryResponse summary() {
        return new DashboardSummaryResponse(
                servers.countByActiveTrue(),
                servers.countByActiveTrueAndStatus(ServerStatus.UP),
                servers.countByActiveTrueAndStatus(ServerStatus.DOWN),
                alerts.countByStatusIn(List.of(AlertStatus.OPEN, AlertStatus.ACTIVE)));
    }
}
