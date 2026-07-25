package com.monitoringplatform.server.alert.rule;

import com.monitoringplatform.server.heartbeat.dto.HeartbeatRequest;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class MetricAlertRuleBoundaryTest {
    private final HighCpuAlertRule cpuRule = new HighCpuAlertRule();
    private final HighMemoryAlertRule memoryRule = new HighMemoryAlertRule();
    private final DiskAlmostFullAlertRule diskRule = new DiskAlmostFullAlertRule();

    @Test
    void cpuAtNinetyIsHealthyAndAboveNinetyIsUnhealthy() {
        assertThat(cpuRule.isUnhealthy(heartbeat(90.0, 0, 0))).isFalse();
        assertThat(cpuRule.isUnhealthy(heartbeat(90.01, 0, 0))).isTrue();
    }

    @Test
    void memoryAtNinetyIsHealthyAndAboveNinetyIsUnhealthy() {
        assertThat(memoryRule.isUnhealthy(heartbeat(0, 90.0, 0))).isFalse();
        assertThat(memoryRule.isUnhealthy(heartbeat(0, 90.01, 0))).isTrue();
    }

    @Test
    void diskAtNinetyFiveIsHealthyAndAboveNinetyFiveIsUnhealthy() {
        assertThat(diskRule.isUnhealthy(heartbeat(0, 0, 95.0))).isFalse();
        assertThat(diskRule.isUnhealthy(heartbeat(0, 0, 95.01))).isTrue();
    }

    private HeartbeatRequest heartbeat(double cpu, double memory, double disk) {
        return new HeartbeatRequest(
                "boundary-host",
                "Linux",
                cpu,
                memory,
                disk,
                Instant.parse("2026-07-25T10:00:00Z")
        );
    }
}
