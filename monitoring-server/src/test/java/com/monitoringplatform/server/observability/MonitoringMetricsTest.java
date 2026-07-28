package com.monitoringplatform.server.observability;

import com.monitoringplatform.server.domain.ServerStatus;
import com.monitoringplatform.server.repository.MonitoredServerRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MonitoringMetricsTest {

    @Test
    void gaugesTrackHealthyDownAndRecoveryCounts() {
        MonitoredServerRepository servers = mock(MonitoredServerRepository.class);
        AtomicLong healthy = new AtomicLong(3);
        AtomicLong down = new AtomicLong(0);
        when(servers.countByActiveTrueAndStatus(ServerStatus.UP))
                .thenAnswer(ignored -> healthy.get());
        when(servers.countByActiveTrueAndStatus(ServerStatus.DOWN))
                .thenAnswer(ignored -> down.get());

        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        new MonitoringMetrics(registry, servers);

        assertGauges(registry, 3, 0);

        healthy.set(2);
        down.set(1);
        assertGauges(registry, 2, 1);

        healthy.set(3);
        down.set(0);
        assertGauges(registry, 3, 0);
    }

    private void assertGauges(
            SimpleMeterRegistry registry,
            double healthy,
            double down
    ) {
        assertThat(registry.get("monitoring.servers.active").gauge().value())
                .isEqualTo(healthy);
        assertThat(registry.get("monitoring.servers.down").gauge().value())
                .isEqualTo(down);
    }
}
