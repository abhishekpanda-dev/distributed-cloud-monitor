package com.monitoringplatform.server.alert;

import com.monitoringplatform.server.alert.dto.AlertResponse;
import com.monitoringplatform.server.api.PageResponse;
import com.monitoringplatform.server.domain.AlertSeverity;
import com.monitoringplatform.server.domain.AlertStatus;
import com.monitoringplatform.server.domain.AlertType;
import com.monitoringplatform.server.heartbeat.ServerNotFoundException;
import com.monitoringplatform.server.repository.MonitoredServerRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Provides alert listings and per-server alert history.
 */
@RestController
@Validated
@RequestMapping("/api/v1")
@Tag(name = "Alerts")
public class AlertController {
    private final AlertService alertService;
    private final MonitoredServerRepository serverRepository;

    public AlertController(
            AlertService alertService,
            MonitoredServerRepository serverRepository
    ) {
        this.alertService = alertService;
        this.serverRepository = serverRepository;
    }

    @GetMapping("/alerts")
    @Operation(summary = "Search paginated alerts", description = "from and to are inclusive alert creation-time bounds.")
    public PageResponse<AlertResponse> findAlerts(
            @RequestParam(required = false) UUID serverId,
            @RequestParam(required = false) AlertType type,
            @RequestParam(required = false) AlertSeverity severity,
            @RequestParam(required = false) AlertStatus status,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("from must not be after to");
        }
        return PageResponse.from(alertService.search(serverId, type, severity, status, from, to,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))),
                AlertResponse::from);
    }

    @GetMapping("/alerts/{id}")
    @Operation(summary = "Get an alert")
    public AlertResponse findAlert(@PathVariable UUID id) {
        return AlertResponse.from(alertService.find(id));
    }

    @PatchMapping("/alerts/{id}/resolve")
    @Operation(summary = "Resolve an alert", description = "Idempotently resolves the alert; an already resolved alert is returned unchanged.")
    public AlertResponse resolveAlert(@PathVariable UUID id) {
        return AlertResponse.from(alertService.resolve(id));
    }

    @GetMapping("/servers/{id}/alerts")
    public List<AlertResponse> findServerAlerts(@PathVariable UUID id) {
        if (!serverRepository.existsById(id)) {
            throw new ServerNotFoundException(id);
        }
        return alertService.findHistory(id).stream().map(AlertResponse::from).toList();
    }
}
