package com.monitoringplatform.server.metrics;

import com.monitoringplatform.server.domain.Heartbeat;
import com.monitoringplatform.server.heartbeat.ServerNotFoundException;
import com.monitoringplatform.server.metrics.dto.LatestMetricsResponse;
import com.monitoringplatform.server.repository.HeartbeatRepository;
import com.monitoringplatform.server.repository.MonitoredServerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.UUID;

/**
 * Implements read-through caching while retaining PostgreSQL as the source of truth.
 */
@Service
public class LatestMetricsService {
    private final LatestMetricsCache cache;
    private final HeartbeatRepository heartbeatRepository;
    private final MonitoredServerRepository serverRepository;

    public LatestMetricsService(
            LatestMetricsCache cache,
            HeartbeatRepository heartbeatRepository,
            MonitoredServerRepository serverRepository
    ) {
        this.cache = cache;
        this.heartbeatRepository = heartbeatRepository;
        this.serverRepository = serverRepository;
    }

    /**
     * Returns cached latest metrics or repopulates the cache from PostgreSQL.
     */
    @Transactional(readOnly = true)
    public LatestMetricsResponse getLatest(UUID serverId) {
        if (!serverRepository.existsById(serverId)) {
            throw new ServerNotFoundException(serverId);
        }
        LatestMetricsCache.CacheLookup cacheLookup = cache.get(serverId);
        if (cacheLookup.value().isPresent()) {
            return cacheLookup.value().orElseThrow();
        }

        LatestMetricsResponse response = heartbeatRepository
                .findFirstByServerIdOrderByReceivedAtDesc(serverId)
                .map(LatestMetricsResponse::from)
                .orElseThrow(() -> new LatestMetricsNotFoundException(serverId));
        if (cacheLookup.redisAvailable()) {
            cache.put(response);
        }
        return response;
    }

    /**
     * Schedules a cache update only after the heartbeat transaction commits.
     */
    public void cacheAfterCommit(Heartbeat heartbeat) {
        LatestMetricsResponse response = LatestMetricsResponse.from(heartbeat);
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            cache.put(response);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        cache.put(response);
                    }
                }
        );
    }
}
