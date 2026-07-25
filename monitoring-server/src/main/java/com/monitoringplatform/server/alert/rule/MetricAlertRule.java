package com.monitoringplatform.server.alert.rule;

import com.monitoringplatform.server.domain.AlertSeverity;
import com.monitoringplatform.server.domain.AlertType;
import com.monitoringplatform.server.heartbeat.dto.HeartbeatRequest;

/**
 * Strategy for evaluating one heartbeat metric and describing its alert.
 */
public interface MetricAlertRule {

    /**
     * Returns the alert type owned by this rule.
     */
    AlertType alertType();

    /**
     * Returns the severity used when this rule opens an alert.
     */
    AlertSeverity severity();

    /**
     * Determines whether the rule's metric is outside its healthy range.
     */
    boolean isUnhealthy(HeartbeatRequest heartbeat);

    /**
     * Builds a diagnostic message without including credentials or secrets.
     */
    String message(HeartbeatRequest heartbeat);
}
