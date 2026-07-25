package com.monitoringplatform.server.metrics;

import com.monitoringplatform.server.domain.Heartbeat;
import com.monitoringplatform.server.domain.MonitoredServer;
import com.monitoringplatform.server.metrics.dto.LatestMetricsResponse;
import com.monitoringplatform.server.repository.HeartbeatRepository;
import com.monitoringplatform.server.repository.MonitoredServerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LatestMetricsServiceTest {
    private LatestMetricsCache cache;
    private HeartbeatRepository heartbeatRepository;
    private MonitoredServerRepository serverRepository;
    private LatestMetricsService service;
    private UUID serverId;

    @BeforeEach
    void setUp() {
        cache = mock(LatestMetricsCache.class);
        heartbeatRepository = mock(HeartbeatRepository.class);
        serverRepository = mock(MonitoredServerRepository.class);
        service = new LatestMetricsService(cache, heartbeatRepository, serverRepository);
        serverId = UUID.randomUUID();

        when(serverRepository.existsById(serverId)).thenReturn(true);
        Heartbeat persistedHeartbeat = heartbeat(serverId);
        when(heartbeatRepository.findFirstByServerIdOrderByReceivedAtDesc(serverId))
                .thenReturn(Optional.of(persistedHeartbeat));
    }

    @Test
    void redisReadFailureReturnsPostgresDataWithoutCacheWrite() {
        when(cache.get(serverId)).thenReturn(
                LatestMetricsCache.CacheLookup.unavailable());

        LatestMetricsResponse response = service.getLatest(serverId);

        assertThat(response.serverId()).isEqualTo(serverId);
        assertThat(response.cpuUsage()).isEqualTo(42.5);
        verify(heartbeatRepository).findFirstByServerIdOrderByReceivedAtDesc(serverId);
        verify(cache, never()).put(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void successfulRedisMissReturnsPostgresDataAndRepopulatesCache() {
        when(cache.get(serverId)).thenReturn(LatestMetricsCache.CacheLookup.miss());

        LatestMetricsResponse response = service.getLatest(serverId);

        assertThat(response.serverId()).isEqualTo(serverId);
        verify(cache).put(response);
    }

    private Heartbeat heartbeat(UUID id) {
        MonitoredServer server = mock(MonitoredServer.class);
        when(server.getId()).thenReturn(id);
        Heartbeat value = mock(Heartbeat.class);
        when(value.getId()).thenReturn(UUID.randomUUID());
        when(value.getServer()).thenReturn(server);
        when(value.getCpuUsage()).thenReturn(42.5);
        when(value.getMemoryUsage()).thenReturn(50.0);
        when(value.getDiskUsage()).thenReturn(60.0);
        when(value.getRecordedAt()).thenReturn(Instant.parse("2026-07-25T10:00:00Z"));
        when(value.getReceivedAt()).thenReturn(Instant.parse("2026-07-25T10:00:01Z"));
        return value;
    }
}
