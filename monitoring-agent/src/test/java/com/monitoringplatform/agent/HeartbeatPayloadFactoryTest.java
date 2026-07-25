package com.monitoringplatform.agent;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HeartbeatPayloadFactoryTest {
    @Test
    void constructsPayloadFromMetricsAndConfiguration() {
        Instant recordedAt = Instant.parse("2026-07-25T10:15:30Z");
        HeartbeatPayloadFactory factory = new HeartbeatPayloadFactory(
                "host-1",
                Clock.fixed(recordedAt, ZoneOffset.UTC)
        );

        HeartbeatPayload payload = factory.create(
                new SystemMetrics("Linux 6.8", 12.5, 63.25, 41.0)
        );

        assertEquals("host-1", payload.hostname());
        assertEquals("Linux 6.8", payload.osName());
        assertEquals(12.5, payload.cpuUsage());
        assertEquals(63.25, payload.memoryUsage());
        assertEquals(41.0, payload.diskUsage());
        assertEquals(recordedAt, payload.recordedAt());
    }
}
