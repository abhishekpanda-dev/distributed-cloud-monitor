package com.monitoringplatform.server.heartbeat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.monitoringplatform.server.domain.ServerStatus;
import com.monitoringplatform.server.domain.AlertStatus;
import com.monitoringplatform.server.domain.AlertType;
import com.monitoringplatform.server.repository.AlertRepository;
import com.monitoringplatform.server.repository.HeartbeatRepository;
import com.monitoringplatform.server.repository.MonitoredServerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class HeartbeatIngestionIntegrationTest {

    private static final String AGENT_KEY_HEADER = "X-Agent-Key";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;
    private final MonitoredServerRepository serverRepository;
    private final HeartbeatRepository heartbeatRepository;
    private final AlertRepository alertRepository;

    @Autowired
    HeartbeatIngestionIntegrationTest(
            MockMvc mockMvc,
            ObjectMapper objectMapper,
            MonitoredServerRepository serverRepository,
            HeartbeatRepository heartbeatRepository,
            AlertRepository alertRepository
    ) {
        this.mockMvc = mockMvc;
        this.objectMapper = objectMapper;
        this.serverRepository = serverRepository;
        this.heartbeatRepository = heartbeatRepository;
        this.alertRepository = alertRepository;
    }

    @Test
    void validHeartbeatIsPersistedAndMarksServerUp() throws Exception {
        RegisteredAgent agent = registerAgent("valid-heartbeat-server");
        Instant beforeRequest = Instant.now();

        String response = mockMvc.perform(post(heartbeatUrl(agent.serverId()))
                        .header(AGENT_KEY_HEADER, agent.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validHeartbeat("valid-heartbeat-server")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.heartbeatId").isNotEmpty())
                .andExpect(jsonPath("$.serverId").value(agent.serverId().toString()))
                .andExpect(jsonPath("$.serverStatus").value("UP"))
                .andExpect(jsonPath("$.agentApiKey").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString();

        UUID heartbeatId = UUID.fromString(objectMapper.readTree(response).get("heartbeatId").asText());
        assertThat(heartbeatRepository.findById(heartbeatId))
                .hasValueSatisfying(heartbeat -> {
                    assertThat(heartbeat.getCpuUsage()).isEqualTo(41.5);
                    assertThat(heartbeat.getMemoryUsage()).isEqualTo(72.0);
                    assertThat(heartbeat.getDiskUsage()).isEqualTo(31.2);
                    assertThat(heartbeat.getRecordedAt())
                            .isEqualTo(Instant.parse("2026-07-24T10:00:00Z"));
                    assertThat(heartbeat.getReceivedAt()).isAfterOrEqualTo(beforeRequest);
                });
        assertThat(serverRepository.findById(agent.serverId()))
                .hasValueSatisfying(server -> {
                    assertThat(server.getStatus()).isEqualTo(ServerStatus.UP);
                    assertThat(server.getLastHeartbeatAt()).isAfterOrEqualTo(beforeRequest);
                });
    }

    @Test
    void missingAgentKeyIsUnauthorized() throws Exception {
        RegisteredAgent agent = registerAgent("missing-key-server");

        mockMvc.perform(post(heartbeatUrl(agent.serverId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validHeartbeat("missing-key-server")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("A valid agent API key is required"));
    }

    @Test
    void invalidAgentKeyIsUnauthorized() throws Exception {
        RegisteredAgent agent = registerAgent("invalid-key-server");

        mockMvc.perform(post(heartbeatUrl(agent.serverId()))
                        .header(AGENT_KEY_HEADER, "agent_not-valid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validHeartbeat("invalid-key-server")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void keyBelongingToDifferentServerIsUnauthorized() throws Exception {
        RegisteredAgent target = registerAgent("target-server");
        RegisteredAgent other = registerAgent("other-server");

        mockMvc.perform(post(heartbeatUrl(target.serverId()))
                        .header(AGENT_KEY_HEADER, other.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validHeartbeat("target-server")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void unknownServerIdIsNotFound() throws Exception {
        UUID unknownId = UUID.randomUUID();

        mockMvc.perform(post(heartbeatUrl(unknownId))
                        .header(AGENT_KEY_HEADER, "agent_any-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validHeartbeat("unknown-server")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value(
                        "Monitored server '" + unknownId + "' was not found"));
    }

    @Test
    void invalidMetricRangesAreRejectedWithoutPersistence() throws Exception {
        RegisteredAgent agent = registerAgent("invalid-metrics-server");
        long heartbeatCountBefore = heartbeatRepository.count();

        mockMvc.perform(post(heartbeatUrl(agent.serverId()))
                        .header(AGENT_KEY_HEADER, agent.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "hostname": "invalid-metrics-server",
                                  "osName": "Linux",
                                  "cpuUsage": 100.1,
                                  "memoryUsage": -0.1,
                                  "diskUsage": 101,
                                  "recordedAt": "2026-07-24T10:00:00Z"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.cpuUsage").exists())
                .andExpect(jsonPath("$.validationErrors.memoryUsage").exists())
                .andExpect(jsonPath("$.validationErrors.diskUsage").exists());

        assertThat(heartbeatRepository.count()).isEqualTo(heartbeatCountBefore);
    }

    @Test
    void metricAlertOpensOnceAndResolvesWhenCpuRecovers() throws Exception {
        RegisteredAgent agent = registerAgent("metric-transition-server");

        submitHeartbeat(agent, "metric-transition-server", 90.0, 40.0, 30.0);
        assertThat(metricAlerts(agent, AlertType.HIGH_CPU)).isEmpty();

        submitHeartbeat(agent, "metric-transition-server", 90.01, 40.0, 30.0);
        submitHeartbeat(agent, "metric-transition-server", 99.0, 40.0, 30.0);
        assertThat(metricAlerts(agent, AlertType.HIGH_CPU))
                .singleElement()
                .satisfies(alert ->
                        assertThat(alert.getStatus()).isEqualTo(AlertStatus.OPEN));

        submitHeartbeat(agent, "metric-transition-server", 90.0, 40.0, 30.0);
        assertThat(metricAlerts(agent, AlertType.HIGH_CPU))
                .singleElement()
                .satisfies(alert -> {
                    assertThat(alert.getStatus()).isEqualTo(AlertStatus.RESOLVED);
                    assertThat(alert.getResolvedAt()).isNotNull();
                });
    }

    private RegisteredAgent registerAgent(String hostname) throws Exception {
        String response = mockMvc.perform(post("/api/v1/agents/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "hostname": "%s",
                                  "ipAddress": "192.0.2.30",
                                  "osName": "Linux"
                                }
                                """.formatted(hostname)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode json = objectMapper.readTree(response);
        return new RegisteredAgent(
                UUID.fromString(json.get("serverId").asText()),
                json.get("agentApiKey").asText()
        );
    }

    private String heartbeatUrl(UUID serverId) {
        return "/api/v1/agents/" + serverId + "/heartbeats";
    }

    private String validHeartbeat(String hostname) {
        return """
                {
                  "hostname": "%s",
                  "osName": "Linux",
                  "cpuUsage": 41.5,
                  "memoryUsage": 72.0,
                  "diskUsage": 31.2,
                  "recordedAt": "2026-07-24T10:00:00Z"
                }
                """.formatted(hostname);
    }

    private void submitHeartbeat(
            RegisteredAgent agent,
            String hostname,
            double cpu,
            double memory,
            double disk
    ) throws Exception {
        mockMvc.perform(post(heartbeatUrl(agent.serverId()))
                        .header(AGENT_KEY_HEADER, agent.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "hostname": "%s",
                                  "osName": "Linux",
                                  "cpuUsage": %s,
                                  "memoryUsage": %s,
                                  "diskUsage": %s,
                                  "recordedAt": "2026-07-24T10:00:00Z"
                                }
                                """.formatted(hostname, cpu, memory, disk)))
                .andExpect(status().isCreated());
    }

    private java.util.List<com.monitoringplatform.server.domain.Alert> metricAlerts(
            RegisteredAgent agent,
            AlertType type
    ) {
        return alertRepository.findAllByServerIdOrderByCreatedAtDesc(agent.serverId())
                .stream()
                .filter(alert -> alert.getType() == type)
                .toList();
    }

    private record RegisteredAgent(UUID serverId, String apiKey) {
    }
}
