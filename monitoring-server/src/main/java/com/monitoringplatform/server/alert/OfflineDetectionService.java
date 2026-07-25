package com.monitoringplatform.server.alert;

import com.monitoringplatform.server.domain.MonitoredServer;
import com.monitoringplatform.server.domain.ServerStatus;
import com.monitoringplatform.server.repository.MonitoredServerRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Periodically marks stale monitored servers down and raises one offline alert.
 */
@Service
public class OfflineDetectionService {
    private final MonitoredServerRepository serverRepository;
    private final AlertService alertService;
    private final Clock clock;
    private final Duration offlineThreshold;

    public OfflineDetectionService(
            MonitoredServerRepository serverRepository,
            AlertService alertService,
            Clock clock,
            @Value("${monitoring.offline-threshold:60s}") Duration offlineThreshold
    ) {
        this.serverRepository = serverRepository;
        this.alertService = alertService;
        this.clock = clock;
        this.offlineThreshold = offlineThreshold;
    }

    /**
     * Checks every registered server against the configured staleness threshold.
     */
    @Scheduled(fixedDelayString = "${monitoring.offline-check-interval:30s}")
    @Transactional
    public void detectOfflineServers() {
        Instant cutoff = Instant.now(clock).minus(offlineThreshold);
        for (MonitoredServer server : serverRepository.findAll()) {
            if (isOffline(server, cutoff)) {
                server.markOffline();
                alertService.createOfflineAlert(server);
            }
        }
    }

    private boolean isOffline(MonitoredServer server, Instant cutoff) {
        Instant referenceTime = server.getLastHeartbeatAt() == null
                ? server.getRegisteredAt()
                : server.getLastHeartbeatAt();
        return referenceTime.isBefore(cutoff);
    }
}
