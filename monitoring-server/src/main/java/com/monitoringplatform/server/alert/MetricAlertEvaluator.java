package com.monitoringplatform.server.alert;

import com.monitoringplatform.server.alert.rule.MetricAlertRule;
import com.monitoringplatform.server.domain.MonitoredServer;
import com.monitoringplatform.server.heartbeat.dto.HeartbeatRequest;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Applies every registered metric-alert strategy to an accepted heartbeat.
 */
@Service
public class MetricAlertEvaluator {
    private final List<MetricAlertRule> rules;
    private final AlertService alertService;

    public MetricAlertEvaluator(List<MetricAlertRule> rules, AlertService alertService) {
        this.rules = List.copyOf(rules);
        this.alertService = alertService;
    }

    /**
     * Opens or resolves each rule's alert according to the current measurement.
     *
     * @param server authenticated monitored server
     * @param heartbeat accepted heartbeat payload
     */
    public void evaluate(MonitoredServer server, HeartbeatRequest heartbeat) {
        for (MetricAlertRule rule : rules) {
            if (rule.isUnhealthy(heartbeat)) {
                alertService.createMetricAlert(
                        server,
                        rule.alertType(),
                        rule.severity(),
                        rule.message(heartbeat)
                );
            } else {
                alertService.resolveMetricAlert(server.getId(), rule.alertType());
            }
        }
    }
}
