package com.monitoringplatform.agent;

import java.time.Clock;
import java.time.Instant;

public final class HeartbeatPayloadFactory {
    private final String hostname;
    private final Clock clock;

    public HeartbeatPayloadFactory(String hostname, Clock clock) {
        this.hostname = hostname;
        this.clock = clock;
    }

    public HeartbeatPayload create(SystemMetrics metrics) {
        return new HeartbeatPayload(
                hostname,
                metrics.osName(),
                metrics.cpuUsage(),
                metrics.memoryUsage(),
                metrics.diskUsage(),
                Instant.now(clock)
        );
    }
}
