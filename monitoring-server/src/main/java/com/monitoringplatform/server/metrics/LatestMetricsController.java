package com.monitoringplatform.server.metrics;

import com.monitoringplatform.server.metrics.dto.LatestMetricsResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Exposes the latest metrics reported by each monitored server.
 */
@RestController
@RequestMapping("/api/v1/servers")
public class LatestMetricsController {
    private final LatestMetricsService latestMetricsService;

    public LatestMetricsController(LatestMetricsService latestMetricsService) {
        this.latestMetricsService = latestMetricsService;
    }

    @GetMapping("/{id}/metrics/latest")
    public LatestMetricsResponse getLatest(@PathVariable UUID id) {
        return latestMetricsService.getLatest(id);
    }
}
