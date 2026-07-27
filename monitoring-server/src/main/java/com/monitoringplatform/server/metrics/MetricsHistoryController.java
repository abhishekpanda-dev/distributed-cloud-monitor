package com.monitoringplatform.server.metrics;

import com.monitoringplatform.server.api.PageResponse;
import com.monitoringplatform.server.heartbeat.ServerNotFoundException;
import com.monitoringplatform.server.metrics.dto.MetricsHistoryResponse;
import com.monitoringplatform.server.repository.HeartbeatRepository;
import com.monitoringplatform.server.repository.MonitoredServerRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.UUID;

@Validated
@RestController
@RequestMapping("/api/v1/servers")
@Tag(name = "Metrics")
public class MetricsHistoryController {
    private final MonitoredServerRepository servers;
    private final HeartbeatRepository heartbeats;

    public MetricsHistoryController(MonitoredServerRepository servers, HeartbeatRepository heartbeats) {
        this.servers = servers;
        this.heartbeats = heartbeats;
    }

    @GetMapping("/{id}/metrics/history")
    @Operation(summary = "Get paginated metrics history", description = "The from and to bounds are inclusive and apply to the agent-recorded timestamp.")
    public PageResponse<MetricsHistoryResponse> history(
            @PathVariable UUID id,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        if (!servers.existsById(id)) {
            throw new ServerNotFoundException(id);
        }
        Instant lower = from == null ? Instant.EPOCH : from;
        Instant upper = to == null ? Instant.parse("9999-12-31T23:59:59.999999999Z") : to;
        if (lower.isAfter(upper)) {
            throw new IllegalArgumentException("from must not be after to");
        }
        return PageResponse.from(heartbeats.findByServerIdAndRecordedAtBetween(id, lower, upper,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "recordedAt"))),
                MetricsHistoryResponse::from);
    }
}
