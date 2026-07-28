package com.monitoringplatform.server.observability;

import com.monitoringplatform.server.domain.AlertSeverity;
import com.monitoringplatform.server.domain.AlertType;
import com.monitoringplatform.server.domain.ServerStatus;
import com.monitoringplatform.server.repository.MonitoredServerRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

@Component
public class MonitoringMetrics {
    private final MeterRegistry registry;
    private final Counter heartbeatsReceived;
    private final Counter validationFailures;
    private final Timer heartbeatProcessing;

    public MonitoringMetrics(
            MeterRegistry registry,
            MonitoredServerRepository servers
    ) {
        this.registry = registry;
        this.heartbeatsReceived = Counter.builder("monitoring.heartbeats.received")
                .description("Successfully processed agent heartbeats")
                .register(registry);
        this.validationFailures = Counter.builder("monitoring.validation.failures")
                .description("Requests rejected by bean validation")
                .register(registry);
        this.heartbeatProcessing = Timer.builder("monitoring.heartbeat.processing")
                .description("Heartbeat ingestion processing duration")
                .publishPercentileHistogram()
                .register(registry);
        for (AlertType type : AlertType.values()) {
            for (AlertSeverity severity : AlertSeverity.values()) {
                alertCounter(type, severity);
            }
        }

        Gauge.builder("monitoring.servers.active", servers,
                        repository -> repository.countByActiveTrueAndStatus(ServerStatus.UP))
                .description("Active registered servers currently healthy")
                .register(registry);
        Gauge.builder("monitoring.servers.down", servers,
                        repository -> repository.countByActiveTrueAndStatus(ServerStatus.DOWN))
                .description("Active servers currently down")
                .register(registry);
    }

    public Timer.Sample startHeartbeatProcessing() {
        return Timer.start(registry);
    }

    public void finishHeartbeatProcessing(Timer.Sample sample) {
        sample.stop(heartbeatProcessing);
    }

    public void heartbeatReceived() {
        heartbeatsReceived.increment();
    }

    public void validationFailed() {
        validationFailures.increment();
    }

    public void alertCreated(AlertType type, AlertSeverity severity) {
        alertCounter(type, severity).increment();
    }

    private Counter alertCounter(AlertType type, AlertSeverity severity) {
        return Counter.builder("monitoring.alerts.created")
                .description("Alerts created by type and severity")
                .tag("type", type.name())
                .tag("severity", severity.name())
                .register(registry);
    }
}
