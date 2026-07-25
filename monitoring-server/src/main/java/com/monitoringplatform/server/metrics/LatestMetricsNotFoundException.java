package com.monitoringplatform.server.metrics;

import java.util.UUID;

/**
 * Indicates that a registered server has no persisted heartbeat metrics.
 */
public class LatestMetricsNotFoundException extends RuntimeException {
    public LatestMetricsNotFoundException(UUID serverId) {
        super("No heartbeat metrics exist for monitored server '" + serverId + "'");
    }
}
