package com.monitoringplatform.agent;

import java.net.URI;
import java.time.Duration;
import java.util.Map;

public record AgentConfiguration(
        URI monitoringServerUrl,
        String hostname,
        String apiKey,
        Duration heartbeatInterval
) {
    private static final int DEFAULT_HEARTBEAT_INTERVAL_SECONDS = 5;

    public static AgentConfiguration fromEnvironment() {
        return fromEnvironment(System.getenv());
    }

    static AgentConfiguration fromEnvironment(Map<String, String> environment) {
        URI serverUrl = parseHttpUrl(required(environment, "MONITORING_SERVER_URL"));
        String hostname = required(environment, "AGENT_HOSTNAME");
        String apiKey = required(environment, "AGENT_API_KEY");
        Duration interval = parseInterval(environment.get("HEARTBEAT_INTERVAL_SECONDS"));
        return new AgentConfiguration(serverUrl, hostname, apiKey, interval);
    }

    private static String required(Map<String, String> environment, String name) {
        String value = environment.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must be set and must not be blank");
        }
        return value.trim();
    }

    private static URI parseHttpUrl(String value) {
        try {
            URI uri = URI.create(value);
            if (!"http".equalsIgnoreCase(uri.getScheme())
                    && !"https".equalsIgnoreCase(uri.getScheme())) {
                throw new IllegalArgumentException(
                        "MONITORING_SERVER_URL must use http or https");
            }
            if (uri.getHost() == null) {
                throw new IllegalArgumentException(
                        "MONITORING_SERVER_URL must be an absolute URL");
            }
            return uri;
        } catch (IllegalArgumentException exception) {
            if (exception.getMessage() != null
                    && exception.getMessage().startsWith("MONITORING_SERVER_URL")) {
                throw exception;
            }
            throw new IllegalArgumentException("MONITORING_SERVER_URL is invalid", exception);
        }
    }

    private static Duration parseInterval(String value) {
        if (value == null || value.isBlank()) {
            return Duration.ofSeconds(DEFAULT_HEARTBEAT_INTERVAL_SECONDS);
        }
        try {
            long seconds = Long.parseLong(value.trim());
            if (seconds <= 0) {
                throw new IllegalArgumentException(
                        "HEARTBEAT_INTERVAL_SECONDS must be a positive integer");
            }
            return Duration.ofSeconds(seconds);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    "HEARTBEAT_INTERVAL_SECONDS must be a positive integer", exception);
        }
    }
}
