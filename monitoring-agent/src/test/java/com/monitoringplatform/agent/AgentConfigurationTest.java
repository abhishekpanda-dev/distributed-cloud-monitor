package com.monitoringplatform.agent;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AgentConfigurationTest {
    @Test
    void loadsValidConfiguration() {
        AgentConfiguration configuration = AgentConfiguration.fromEnvironment(Map.of(
                "MONITORING_SERVER_URL",
                "https://monitor.example/api/v1/agents/123/heartbeats",
                "AGENT_HOSTNAME", "host-1",
                "AGENT_API_KEY", "secret",
                "HEARTBEAT_INTERVAL_SECONDS", "7"
        ));

        assertEquals("host-1", configuration.hostname());
        assertEquals(Duration.ofSeconds(7), configuration.heartbeatInterval());
    }

    @Test
    void defaultsHeartbeatIntervalToFiveSeconds() {
        Map<String, String> environment = validEnvironment();
        environment.remove("HEARTBEAT_INTERVAL_SECONDS");

        assertEquals(
                Duration.ofSeconds(5),
                AgentConfiguration.fromEnvironment(environment).heartbeatInterval()
        );
    }

    @Test
    void rejectsMissingRequiredValue() {
        Map<String, String> environment = validEnvironment();
        environment.remove("AGENT_API_KEY");

        assertThrows(
                IllegalArgumentException.class,
                () -> AgentConfiguration.fromEnvironment(environment)
        );
    }

    @Test
    void rejectsInvalidUrlAndInterval() {
        Map<String, String> badUrl = validEnvironment();
        badUrl.put("MONITORING_SERVER_URL", "file:///tmp/heartbeats");
        assertThrows(IllegalArgumentException.class,
                () -> AgentConfiguration.fromEnvironment(badUrl));

        Map<String, String> badInterval = validEnvironment();
        badInterval.put("HEARTBEAT_INTERVAL_SECONDS", "0");
        assertThrows(IllegalArgumentException.class,
                () -> AgentConfiguration.fromEnvironment(badInterval));
    }

    private static Map<String, String> validEnvironment() {
        return new HashMap<>(Map.of(
                "MONITORING_SERVER_URL", "http://localhost:8080/heartbeats",
                "AGENT_HOSTNAME", "host-1",
                "AGENT_API_KEY", "secret",
                "HEARTBEAT_INTERVAL_SECONDS", "5"
        ));
    }
}
