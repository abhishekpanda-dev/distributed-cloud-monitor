package com.monitoringplatform.server.alert;

import com.monitoringplatform.server.alert.dto.AlertResponse;
import com.monitoringplatform.server.domain.AlertStatus;
import com.monitoringplatform.server.heartbeat.ServerNotFoundException;
import com.monitoringplatform.server.repository.MonitoredServerRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Provides alert listings and per-server alert history.
 */
@RestController
@RequestMapping("/api/v1")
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
    public List<AlertResponse> findAlerts(
            @RequestParam(required = false) AlertStatus status
    ) {
        return alertService.findAll(status).stream().map(AlertResponse::from).toList();
    }

    @GetMapping("/servers/{id}/alerts")
    public List<AlertResponse> findServerAlerts(@PathVariable UUID id) {
        if (!serverRepository.existsById(id)) {
            throw new ServerNotFoundException(id);
        }
        return alertService.findHistory(id).stream().map(AlertResponse::from).toList();
    }
}
