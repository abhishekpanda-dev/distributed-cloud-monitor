package com.monitoringplatform.agent;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public final class HeartbeatClient {
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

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

    public int send(HeartbeatPayload payload) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .timeout(READ_TIMEOUT)
                .header("Content-Type", "application/json")
                .header("X-Agent-Key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(toJson(payload)))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private String toJson(HeartbeatPayload payload) throws JsonProcessingException {
        return objectMapper.writeValueAsString(payload);
    }
}
