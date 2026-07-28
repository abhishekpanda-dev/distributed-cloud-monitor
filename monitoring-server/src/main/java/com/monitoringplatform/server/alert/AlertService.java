package com.monitoringplatform.server.alert;

import com.monitoringplatform.server.domain.Alert;
import com.monitoringplatform.server.domain.AlertSeverity;
import com.monitoringplatform.server.domain.AlertStatus;
import com.monitoringplatform.server.domain.AlertType;
import com.monitoringplatform.server.domain.MonitoredServer;
import com.monitoringplatform.server.repository.AlertRepository;
import com.monitoringplatform.server.realtime.RealtimeEventPublisher;
import com.monitoringplatform.server.observability.MonitoringMetrics;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Owns alert creation, duplicate prevention, resolution, and history queries.
 */
@Service
public class AlertService {
    private static final AlertType OFFLINE_TYPE = AlertType.SERVER_OFFLINE;
    private static final AlertStatus ACTIVE_STATUS = AlertStatus.ACTIVE;
    private static final List<AlertType> OFFLINE_TYPES =
            List.of(AlertType.SERVER_OFFLINE, AlertType.SERVER_DOWN);
    private static final List<AlertStatus> UNRESOLVED_STATUSES =
            List.of(AlertStatus.ACTIVE, AlertStatus.OPEN);

    private final AlertRepository alertRepository;
    private final Clock clock;
    private final RealtimeEventPublisher events;
    private final MonitoringMetrics metrics;

    public AlertService(
            AlertRepository alertRepository,
            Clock clock,
            RealtimeEventPublisher events,
            MonitoringMetrics metrics
    ) {
        this.alertRepository = alertRepository;
        this.clock = clock;
        this.events = events;
        this.metrics = metrics;
    }

    /**
     * Creates the server's offline alert unless one is already active.
     *
     * @param server server that stopped reporting
     * @return the existing or newly persisted active alert
     */
    @Transactional
    public Alert createOfflineAlert(MonitoredServer server) {
        return findActiveOfflineAlert(server.getId()).orElseGet(() -> {
            Alert alert = alertRepository.save(new Alert(
                        server,
                        OFFLINE_TYPE,
                        AlertSeverity.CRITICAL,
                        "Server '%s' is offline".formatted(server.getHostname()),
                        ACTIVE_STATUS,
                        Instant.now(clock)
            ));
            metrics.alertCreated(OFFLINE_TYPE, AlertSeverity.CRITICAL);
            events.alertOpened(alert);
            return alert;
        });
    }

    /**
     * Resolves an active offline alert if one exists.
     *
     * @param serverId monitored server identifier
     * @return {@code true} when an alert was resolved
     */
    @Transactional
    public boolean resolveOfflineAlert(UUID serverId) {
        return findActiveOfflineAlert(serverId)
                .map(alert -> {
                    alert.resolve(Instant.now(clock));
                    events.alertResolved(alert);
                    return true;
                })
                .orElse(false);
    }

    /**
     * Creates an open metric alert unless that metric already has an unresolved alert.
     *
     * @param server monitored server
     * @param type metric alert type
     * @param severity alert severity
     * @param message human-readable diagnostic
     * @return the existing or newly persisted alert
     */
    @Transactional
    public Alert createMetricAlert(
            MonitoredServer server,
            AlertType type,
            AlertSeverity severity,
            String message
    ) {
        return findUnresolvedAlert(server.getId(), type).orElseGet(() -> {
            Alert alert = alertRepository.save(new Alert(
                        server,
                        type,
                        severity,
                        message,
                        AlertStatus.OPEN,
                        Instant.now(clock)
            ));
            metrics.alertCreated(type, severity);
            events.alertOpened(alert);
            return alert;
        });
    }

    /**
     * Resolves the matching metric alert when its measurement becomes healthy.
     *
     * @param serverId monitored server identifier
     * @param type metric alert type
     * @return {@code true} when an alert was resolved
     */
    @Transactional
    public boolean resolveMetricAlert(UUID serverId, AlertType type) {
        return findUnresolvedAlert(serverId, type)
                .map(alert -> {
                    alert.resolve(Instant.now(clock));
                    events.alertResolved(alert);
                    return true;
                })
                .orElse(false);
    }

    /**
     * Finds the active offline alert for a server.
     */
    @Transactional(readOnly = true)
    public Optional<Alert> findActiveOfflineAlert(UUID serverId) {
        return alertRepository.findFirstByServerIdAndTypeInAndStatusIn(
                serverId, OFFLINE_TYPES, UNRESOLVED_STATUSES);
    }

    private Optional<Alert> findUnresolvedAlert(UUID serverId, AlertType type) {
        return alertRepository.findFirstByServerIdAndTypeInAndStatusIn(
                serverId, List.of(type), UNRESOLVED_STATUSES);
    }

    /**
     * Returns every unresolved alert, including legacy {@code OPEN} records.
     */
    @Transactional(readOnly = true)
    public List<Alert> findUnresolved() {
        return alertRepository.findAllByStatusInOrderByCreatedAtDesc(UNRESOLVED_STATUSES);
    }

    /**
     * Returns alert history, optionally filtered by status.
     */
    @Transactional(readOnly = true)
    public List<Alert> findAll(AlertStatus status) {
        return status == null
                ? alertRepository.findAllByOrderByCreatedAtDesc()
                : alertRepository.findAllByStatusOrderByCreatedAtDesc(status);
    }

    /**
     * Returns all alerts for one server, newest first.
     */
    @Transactional(readOnly = true)
    public List<Alert> findHistory(UUID serverId) {
        return alertRepository.findAllByServerIdOrderByCreatedAtDesc(serverId);
    }

    @Transactional(readOnly = true)
    public Alert find(UUID id) {
        return alertRepository.findById(id).orElseThrow(() -> new AlertNotFoundException(id));
    }

    @Transactional
    public Alert resolve(UUID id) {
        Alert alert = find(id);
        if (alert.getStatus() != AlertStatus.RESOLVED) {
            alert.resolve(Instant.now(clock));
            events.alertResolved(alert);
        }
        return alert;
    }

    @Transactional(readOnly = true)
    public Page<Alert> search(
            UUID serverId,
            AlertType type,
            AlertSeverity severity,
            AlertStatus status,
            Instant from,
            Instant to,
            Pageable pageable
    ) {
        Specification<Alert> specification = Specification.where(null);
        if (serverId != null) specification = specification.and(
                (root, query, cb) -> cb.equal(root.get("server").get("id"), serverId));
        if (type != null) specification = specification.and(
                (root, query, cb) -> cb.equal(root.get("type"), type));
        if (severity != null) specification = specification.and(
                (root, query, cb) -> cb.equal(root.get("severity"), severity));
        if (status != null) specification = specification.and(
                (root, query, cb) -> cb.equal(root.get("status"), status));
        if (from != null) specification = specification.and(
                (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), from));
        if (to != null) specification = specification.and(
                (root, query, cb) -> cb.lessThanOrEqualTo(root.get("createdAt"), to));
        return alertRepository.findAll(specification, pageable);
    }
}
