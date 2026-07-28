package com.monitoringplatform.server.heartbeat;

import com.monitoringplatform.server.alert.AlertService;
import com.monitoringplatform.server.alert.MetricAlertEvaluator;
import com.monitoringplatform.server.domain.Heartbeat;
import com.monitoringplatform.server.domain.MonitoredServer;
import com.monitoringplatform.server.heartbeat.dto.HeartbeatRequest;
import com.monitoringplatform.server.heartbeat.dto.HeartbeatResponse;
import com.monitoringplatform.server.metrics.LatestMetricsService;
import com.monitoringplatform.server.observability.MonitoringMetrics;
import com.monitoringplatform.server.repository.HeartbeatRepository;
import com.monitoringplatform.server.repository.MonitoredServerRepository;
import com.monitoringplatform.server.security.AgentAuthenticationService;
import com.monitoringplatform.server.realtime.RealtimeEventPublisher;
import com.monitoringplatform.server.domain.ServerStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import io.micrometer.core.instrument.Timer;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class HeartbeatIngestionService {

    private final MonitoredServerRepository serverRepository;
    private final HeartbeatRepository heartbeatRepository;
    private final AgentAuthenticationService authenticationService;
    private final AlertService alertService;
    private final MetricAlertEvaluator metricAlertEvaluator;
    private final LatestMetricsService latestMetricsService;
    private final Clock clock;
    private final RealtimeEventPublisher events;
    private final MonitoringMetrics metrics;

    public HeartbeatIngestionService(
            MonitoredServerRepository serverRepository,
            HeartbeatRepository heartbeatRepository,
            AgentAuthenticationService authenticationService,
            AlertService alertService,
            MetricAlertEvaluator metricAlertEvaluator,
            LatestMetricsService latestMetricsService,
            Clock clock,
            RealtimeEventPublisher events,
            MonitoringMetrics metrics
    ) {
        this.serverRepository = serverRepository;
        this.heartbeatRepository = heartbeatRepository;
        this.authenticationService = authenticationService;
        this.alertService = alertService;
        this.metricAlertEvaluator = metricAlertEvaluator;
        this.latestMetricsService = latestMetricsService;
        this.clock = clock;
        this.events = events;
        this.metrics = metrics;
    }

    @Transactional
    public HeartbeatResponse ingest(UUID serverId, String agentKey, HeartbeatRequest request) {
        Timer.Sample processing = metrics.startHeartbeatProcessing();
        try {
            MonitoredServer server = serverRepository.findByIdAndActiveTrue(serverId)
                    .orElseThrow(() -> new ServerNotFoundException(serverId));

            authenticationService.authenticate(server, agentKey);
            if (!server.getHostname().equals(request.hostname().trim())) {
                throw new AgentIdentityMismatchException();
            }

            Instant receivedAt = Instant.now(clock);
            ServerStatus previousStatus = server.getStatus();
            Heartbeat heartbeat = heartbeatRepository.save(new Heartbeat(
                    server,
                    request.cpuUsage(),
                    request.memoryUsage(),
                    request.diskUsage(),
                    request.recordedAt(),
                    receivedAt
            ));
            server.recordHeartbeat(receivedAt);
            alertService.resolveOfflineAlert(serverId);
            metricAlertEvaluator.evaluate(server, request);
            latestMetricsService.cacheAfterCommit(heartbeat);
            events.heartbeatAccepted(heartbeat);
            if (previousStatus != ServerStatus.UP) {
                events.serverStatusChanged(server, previousStatus, receivedAt);
            }
            metrics.heartbeatReceived();

            return new HeartbeatResponse(
                    heartbeat.getId(),
                    serverId,
                    receivedAt,
                    server.getStatus()
            );
        } finally {
            metrics.finishHeartbeatProcessing(processing);
        }
    }
}
