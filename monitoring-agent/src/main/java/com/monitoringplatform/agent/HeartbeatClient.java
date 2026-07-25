package com.monitoringplatform.agent;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;

/**
 * Sends authenticated heartbeat payloads and returns sanitized response diagnostics.
 */
public final class HeartbeatClient {
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);
    private static final int MAX_DIAGNOSTIC_BODY_LENGTH = 2_048;

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final URI endpoint;
    private final String apiKey;

    public HeartbeatClient(
            HttpClient httpClient,
            ObjectMapper objectMapper,
            URI endpoint,
            String apiKey
    ) {
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
        this.endpoint = endpoint;
        this.apiKey = apiKey;
    }

    public HeartbeatSendResult send(HeartbeatPayload payload)
            throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .timeout(READ_TIMEOUT)
                .header("Content-Type", "application/json")
                .header("X-Agent-Key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(toJson(payload)))
                .build();
        HttpResponse<String> response =
                httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        return new HeartbeatSendResult(
                response.statusCode(),
                safeResponseBody(response)
        );
    }

    private String toJson(HeartbeatPayload payload) throws JsonProcessingException {
        return objectMapper.writeValueAsString(payload);
    }

    private String safeResponseBody(HttpResponse<String> response) {
        String contentType = response.headers().firstValue("Content-Type")
                .orElse("")
                .toLowerCase(Locale.ROOT);
        String body = response.body();
        if (body == null || body.isBlank()
                || !(contentType.startsWith("application/json")
                || contentType.startsWith("text/plain"))) {
            return null;
        }
        String sanitized = body.replaceAll("[\\r\\n\\t]+", " ").trim();
        return sanitized.substring(0, Math.min(sanitized.length(), MAX_DIAGNOSTIC_BODY_LENGTH));
    }

    /**
     * Non-secret result data suitable for operational logging.
     */
    public record HeartbeatSendResult(int statusCode, String safeResponseBody) {
        public boolean successful() {
            return statusCode >= 200 && statusCode < 300;
        }
    }
}
