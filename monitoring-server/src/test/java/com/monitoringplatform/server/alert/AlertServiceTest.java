package com.monitoringplatform.server.alert;

import com.monitoringplatform.server.domain.Alert;
import com.monitoringplatform.server.domain.AlertSeverity;
import com.monitoringplatform.server.domain.AlertStatus;
import com.monitoringplatform.server.domain.AlertType;
import com.monitoringplatform.server.domain.MonitoredServer;
import com.monitoringplatform.server.repository.AlertRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.monitoringplatform.server.realtime.RealtimeEventPublisher;
import com.monitoringplatform.server.observability.MonitoringMetrics;

class AlertServiceTest {
    private static final Instant NOW = Instant.parse("2026-07-25T12:00:00Z");

    private AlertRepository alertRepository;
    private AlertService alertService;
    private MonitoredServer server;
    private UUID serverId;

    @BeforeEach
    void setUp() {
        alertRepository = mock(AlertRepository.class);
        alertService = new AlertService(
                alertRepository,
                Clock.fixed(NOW, ZoneOffset.UTC),
                mock(RealtimeEventPublisher.class),
                mock(MonitoringMetrics.class)
        );
        server = mock(MonitoredServer.class);
        serverId = UUID.randomUUID();
        when(server.getId()).thenReturn(serverId);
        when(server.getHostname()).thenReturn("service-test-host");
    }

    @Test
    void createsActiveOfflineAlert() {
        when(alertRepository.findFirstByServerIdAndTypeInAndStatusIn(
                serverId,
                List.of(AlertType.SERVER_OFFLINE, AlertType.SERVER_DOWN),
                List.of(AlertStatus.ACTIVE, AlertStatus.OPEN)))
                .thenReturn(Optional.empty());
        when(alertRepository.save(org.mockito.ArgumentMatchers.any(Alert.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Alert alert = alertService.createOfflineAlert(server);

        assertThat(alert.getType()).isEqualTo(AlertType.SERVER_OFFLINE);
        assertThat(alert.getSeverity()).isEqualTo(AlertSeverity.CRITICAL);
        assertThat(alert.getStatus()).isEqualTo(AlertStatus.ACTIVE);
        assertThat(alert.getCreatedAt()).isEqualTo(NOW);
        assertThat(alert.getResolvedAt()).isNull();
    }

    @Test
    void returnsExistingAlertWithoutCreatingDuplicate() {
        Alert existing = activeAlert();
        when(alertRepository.findFirstByServerIdAndTypeInAndStatusIn(
                serverId,
                List.of(AlertType.SERVER_OFFLINE, AlertType.SERVER_DOWN),
                List.of(AlertStatus.ACTIVE, AlertStatus.OPEN)))
                .thenReturn(Optional.of(existing));

        assertThat(alertService.createOfflineAlert(server)).isSameAs(existing);
        verify(alertRepository, never()).save(
                org.mockito.ArgumentMatchers.any(Alert.class));
    }

    @Test
    void resolvesExistingOfflineAlert() {
        Alert existing = activeAlert();
        when(alertRepository.findFirstByServerIdAndTypeInAndStatusIn(
                serverId,
                List.of(AlertType.SERVER_OFFLINE, AlertType.SERVER_DOWN),
                List.of(AlertStatus.ACTIVE, AlertStatus.OPEN)))
                .thenReturn(Optional.of(existing));

        assertThat(alertService.resolveOfflineAlert(serverId)).isTrue();
        assertThat(existing.getStatus()).isEqualTo(AlertStatus.RESOLVED);
        assertThat(existing.getResolvedAt()).isEqualTo(NOW);
    }

    @Test
    void resolutionIsNoOpWithoutActiveAlert() {
        when(alertRepository.findFirstByServerIdAndTypeInAndStatusIn(
                serverId,
                List.of(AlertType.SERVER_OFFLINE, AlertType.SERVER_DOWN),
                List.of(AlertStatus.ACTIVE, AlertStatus.OPEN)))
                .thenReturn(Optional.empty());

        assertThat(alertService.resolveOfflineAlert(serverId)).isFalse();
    }

    @Test
    void metricAlertIsOpenAndNotDuplicated() {
        when(alertRepository.findFirstByServerIdAndTypeInAndStatusIn(
                serverId,
                List.of(AlertType.HIGH_CPU),
                List.of(AlertStatus.ACTIVE, AlertStatus.OPEN)))
                .thenReturn(Optional.empty());
        when(alertRepository.save(org.mockito.ArgumentMatchers.any(Alert.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Alert created = alertService.createMetricAlert(
                server,
                AlertType.HIGH_CPU,
                AlertSeverity.WARNING,
                "CPU is high"
        );

        assertThat(created.getStatus()).isEqualTo(AlertStatus.OPEN);
        assertThat(created.getType()).isEqualTo(AlertType.HIGH_CPU);

        when(alertRepository.findFirstByServerIdAndTypeInAndStatusIn(
                serverId,
                List.of(AlertType.HIGH_CPU),
                List.of(AlertStatus.ACTIVE, AlertStatus.OPEN)))
                .thenReturn(Optional.of(created));

        assertThat(alertService.createMetricAlert(
                server,
                AlertType.HIGH_CPU,
                AlertSeverity.WARNING,
                "CPU remains high"
        )).isSameAs(created);
        verify(alertRepository).save(
                org.mockito.ArgumentMatchers.any(Alert.class));
    }

    @Test
    void healthyMetricResolvesMatchingOpenAlert() {
        Alert existing = new Alert(
                server,
                AlertType.HIGH_MEMORY,
                AlertSeverity.WARNING,
                "Memory is high",
                AlertStatus.OPEN,
                NOW.minusSeconds(30)
        );
        when(alertRepository.findFirstByServerIdAndTypeInAndStatusIn(
                serverId,
                List.of(AlertType.HIGH_MEMORY),
                List.of(AlertStatus.ACTIVE, AlertStatus.OPEN)))
                .thenReturn(Optional.of(existing));

        assertThat(alertService.resolveMetricAlert(
                serverId, AlertType.HIGH_MEMORY)).isTrue();
        assertThat(existing.getStatus()).isEqualTo(AlertStatus.RESOLVED);
        assertThat(existing.getResolvedAt()).isEqualTo(NOW);
    }

    private Alert activeAlert() {
        return new Alert(
                server,
                AlertType.SERVER_OFFLINE,
                AlertSeverity.CRITICAL,
                "Server is offline",
                AlertStatus.ACTIVE,
                NOW.minusSeconds(30)
        );
    }
}
