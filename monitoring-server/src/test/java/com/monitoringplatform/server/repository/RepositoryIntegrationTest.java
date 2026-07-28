package com.monitoringplatform.server.repository;

import com.monitoringplatform.server.domain.Alert;
import com.monitoringplatform.server.domain.AlertSeverity;
import com.monitoringplatform.server.domain.AlertStatus;
import com.monitoringplatform.server.domain.AlertType;
import com.monitoringplatform.server.domain.Heartbeat;
import com.monitoringplatform.server.domain.MonitoredServer;
import com.monitoringplatform.server.domain.ServerStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@DataJpaTest
@TestPropertySource(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true"
})
class RepositoryIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    private final MonitoredServerRepository serverRepository;
    private final HeartbeatRepository heartbeatRepository;
    private final AlertRepository alertRepository;
    private final JdbcTemplate jdbcTemplate;

    @Autowired
    RepositoryIntegrationTest(
            MonitoredServerRepository serverRepository,
            HeartbeatRepository heartbeatRepository,
            AlertRepository alertRepository,
            JdbcTemplate jdbcTemplate
    ) {
        this.serverRepository = serverRepository;
        this.heartbeatRepository = heartbeatRepository;
        this.alertRepository = alertRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Test
    void migrationsRunAndRepositoriesPersistMonitoringDomain() {
        Instant now = Instant.parse("2026-07-25T00:00:00Z");
        MonitoredServer server = serverRepository.saveAndFlush(new MonitoredServer(
                "repository-test-server",
                "192.0.2.10",
                "Linux",
                now,
                ServerStatus.UP,
                "secure-test-hash"
        ));

        Heartbeat heartbeat = heartbeatRepository.saveAndFlush(new Heartbeat(
                server,
                42.5,
                63.0,
                71.25,
                now.minusSeconds(1),
                now
        ));
        Alert alert = alertRepository.saveAndFlush(new Alert(
                server,
                AlertType.HIGH_CPU,
                AlertSeverity.WARNING,
                "CPU usage is above the configured threshold",
                AlertStatus.OPEN,
                now
        ));

        assertThat(server.getId()).isNotNull();
        assertThat(heartbeat.getId()).isNotNull();
        assertThat(alert.getId()).isNotNull();
        assertThat(serverRepository.findByHostname("repository-test-server"))
                .hasValueSatisfying(found -> assertThat(found.getStatus()).isEqualTo(ServerStatus.UP));
        assertThat(heartbeatRepository.findById(heartbeat.getId()))
                .hasValueSatisfying(found -> {
                    assertThat(found.getCpuUsage()).isEqualTo(42.5);
                    assertThat(found.getServer().getId()).isEqualTo(server.getId());
                });
        assertThat(alertRepository.findById(alert.getId()))
                .hasValueSatisfying(found -> {
                    assertThat(found.getType()).isEqualTo(AlertType.HIGH_CPU);
                    assertThat(found.getServer().getId()).isEqualTo(server.getId());
                });
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from flyway_schema_history where version = '1' and success",
                Integer.class
        )).isEqualTo(1);
    }

    @Test
    void statusCountsExcludeSoftDeregisteredServersAndTrackRecovery() {
        Instant now = Instant.parse("2026-07-28T12:00:00Z");
        MonitoredServer first = serverRepository.save(new MonitoredServer(
                "status-count-01", "192.0.2.11", "Linux", now,
                ServerStatus.UP, "hash-01"));
        MonitoredServer second = serverRepository.save(new MonitoredServer(
                "status-count-02", "192.0.2.12", "Linux", now,
                ServerStatus.UP, "hash-02"));
        MonitoredServer third = serverRepository.save(new MonitoredServer(
                "status-count-03", "192.0.2.13", "Linux", now,
                ServerStatus.UP, "hash-03"));
        serverRepository.flush();

        assertServerCounts(3, 0);

        third.markOffline();
        serverRepository.saveAndFlush(third);
        assertServerCounts(2, 1);

        third.recordHeartbeat(now.plusSeconds(5));
        serverRepository.saveAndFlush(third);
        assertServerCounts(3, 0);

        first.deregister(now.plusSeconds(10));
        serverRepository.saveAndFlush(first);
        assertServerCounts(2, 0);
    }

    private void assertServerCounts(long healthy, long down) {
        assertThat(serverRepository.countByActiveTrueAndStatus(ServerStatus.UP))
                .isEqualTo(healthy);
        assertThat(serverRepository.countByActiveTrueAndStatus(ServerStatus.DOWN))
                .isEqualTo(down);
    }
}
