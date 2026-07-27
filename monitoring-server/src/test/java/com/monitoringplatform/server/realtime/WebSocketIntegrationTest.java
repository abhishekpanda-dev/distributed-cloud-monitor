package com.monitoringplatform.server.realtime;

import com.monitoringplatform.server.agent.dto.AgentRegistrationResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.*;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import java.lang.reflect.Type;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WebSocketIntegrationTest {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    @LocalServerPort int port;
    @Autowired TestRestTemplate rest;

    @Test
    void subscribersReceiveStructuredHeartbeatAlertAndRecoveryEvents() throws Exception {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new MappingJackson2MessageConverter());
        StompSession session = client.connectAsync(
                "ws://localhost:" + port + WebSocketConfig.ENDPOINT,
                new StompSessionHandlerAdapter() {}).get(10, TimeUnit.SECONDS);

        BlockingQueue<Map<String, Object>> heartbeatEvents = new LinkedBlockingQueue<>();
        BlockingQueue<Map<String, Object>> alertEvents = new LinkedBlockingQueue<>();
        BlockingQueue<Map<String, Object>> statusEvents = new LinkedBlockingQueue<>();
        subscribe(session, RealtimeEventPublisher.HEARTBEATS_TOPIC, heartbeatEvents);
        subscribe(session, RealtimeEventPublisher.ALERTS_TOPIC, alertEvents);
        subscribe(session, RealtimeEventPublisher.SERVER_STATUS_TOPIC, statusEvents);

        ResponseEntity<AgentRegistrationResponse> registration = rest.postForEntity(
                "/api/v1/agents/register",
                Map.of("hostname", "websocket-host", "ipAddress", "192.0.2.90",
                        "osName", "Linux"),
                AgentRegistrationResponse.class);
        assertThat(registration.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        AgentRegistrationResponse agent = registration.getBody();
        assertThat(agent).isNotNull();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Agent-Key", agent.agentApiKey());
        ResponseEntity<Void> heartbeat = rest.exchange(
                "/api/v1/agents/" + agent.serverId() + "/heartbeats",
                HttpMethod.POST,
                new HttpEntity<>(Map.of(
                        "hostname", "websocket-host",
                        "osName", "Linux",
                        "cpuUsage", 95,
                        "memoryUsage", 25,
                        "diskUsage", 30,
                        "recordedAt", Instant.now().toString()), headers),
                Void.class);
        assertThat(heartbeat.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        assertThat(heartbeatEvents.poll(10, TimeUnit.SECONDS))
                .containsEntry("eventType", "HEARTBEAT_ACCEPTED")
                .containsEntry("serverId", agent.serverId().toString());
        assertThat(alertEvents.poll(10, TimeUnit.SECONDS))
                .containsEntry("eventType", "ALERT_OPENED")
                .containsEntry("alertType", "HIGH_CPU");
        assertThat(statusEvents.poll(10, TimeUnit.SECONDS))
                .containsEntry("eventType", "SERVER_RECOVERED")
                .containsEntry("status", "UP");

        session.disconnect();
        client.stop();
    }

    private void subscribe(
            StompSession session, String destination,
            BlockingQueue<Map<String, Object>> messages)
            {
        session.subscribe(destination,
                new StompFrameHandler() {
                    @Override
                    public Type getPayloadType(StompHeaders headers) {
                        return Map.class;
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public void handleFrame(StompHeaders headers, Object payload) {
                        messages.add((Map<String, Object>) payload);
                    }
                });
    }
}
