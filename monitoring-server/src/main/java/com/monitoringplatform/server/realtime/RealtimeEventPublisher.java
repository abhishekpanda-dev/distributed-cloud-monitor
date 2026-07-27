package com.monitoringplatform.server.realtime;

import com.monitoringplatform.server.domain.Alert;
import com.monitoringplatform.server.domain.Heartbeat;
import com.monitoringplatform.server.domain.MonitoredServer;
import com.monitoringplatform.server.domain.ServerStatus;
import com.monitoringplatform.server.realtime.dto.AlertChangedEvent;
import com.monitoringplatform.server.realtime.dto.HeartbeatAcceptedEvent;
import com.monitoringplatform.server.realtime.dto.ServerStatusChangedEvent;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.time.Instant;

/**
 * Publishes committed state changes to transient STOMP topics. REST remains the
 * durable source for snapshots and history; disconnected clients can miss these messages.
 */
@Component
public class RealtimeEventPublisher {
    public static final String HEARTBEATS_TOPIC = "/topic/heartbeats";
    public static final String ALERTS_TOPIC = "/topic/alerts";
    public static final String SERVER_STATUS_TOPIC = "/topic/server-status";

    private final SimpMessagingTemplate messaging;

    public RealtimeEventPublisher(SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    public void heartbeatAccepted(Heartbeat heartbeat) {
        HeartbeatAcceptedEvent event = new HeartbeatAcceptedEvent(
                "HEARTBEAT_ACCEPTED", heartbeat.getId(), heartbeat.getServer().getId(),
                heartbeat.getServer().getHostname(), heartbeat.getCpuUsage(),
                heartbeat.getMemoryUsage(), heartbeat.getDiskUsage(), heartbeat.getRecordedAt(),
                heartbeat.getReceivedAt());
        afterCommit(() -> messaging.convertAndSend(HEARTBEATS_TOPIC, event));
    }

    public void alertOpened(Alert alert) {
        sendAlert("ALERT_OPENED", alert, alert.getCreatedAt());
    }

    public void alertResolved(Alert alert) {
        sendAlert("ALERT_RESOLVED", alert, alert.getResolvedAt());
    }

    private void sendAlert(String type, Alert alert, Instant occurredAt) {
        AlertChangedEvent event = new AlertChangedEvent(
                type, alert.getId(), alert.getServer().getId(), alert.getType(),
                alert.getSeverity(), alert.getStatus(), alert.getMessage(), alert.getCreatedAt(),
                alert.getResolvedAt(), occurredAt);
        afterCommit(() -> messaging.convertAndSend(ALERTS_TOPIC, event));
    }

    public void serverStatusChanged(
            MonitoredServer server, ServerStatus previousStatus, Instant occurredAt) {
        String type = server.getStatus() == ServerStatus.UP
                ? "SERVER_RECOVERED" : "SERVER_DOWN";
        ServerStatusChangedEvent event = new ServerStatusChangedEvent(
                type, server.getId(), server.getHostname(), previousStatus,
                server.getStatus(), occurredAt);
        afterCommit(() -> messaging.convertAndSend(SERVER_STATUS_TOPIC, event));
    }

    private void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        action.run();
                    }
                });
    }
}
