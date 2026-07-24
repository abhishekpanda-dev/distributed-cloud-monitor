package com.monitoringplatform.server.agent;

import com.monitoringplatform.server.domain.ServerStatus;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class AgentRegistrationIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    private final MockMvc mockMvc;
    private final MonitoredServerRepository serverRepository;

    @Autowired
    AgentRegistrationIntegrationTest(
            MockMvc mockMvc,
            MonitoredServerRepository serverRepository
    ) {
        this.mockMvc = mockMvc;
        this.serverRepository = serverRepository;
    }

    @Test
    void registersAgentAndStoresOnlyHashedCredential() throws Exception {
        String response = mockMvc.perform(post("/api/v1/agents/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "hostname": "milestone-2-server",
                                  "ipAddress": "192.0.2.20",
                                  "osName": "Linux"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.serverId").isNotEmpty())
                .andExpect(jsonPath("$.hostname").value("milestone-2-server"))
                .andExpect(jsonPath("$.agentApiKey").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String rawKey = response.replaceAll(".*\"agentApiKey\":\"([^\"]+)\".*", "$1");
        assertThat(rawKey).startsWith("agent_").hasSize(49);
        assertThat(serverRepository.findByHostname("milestone-2-server"))
                .hasValueSatisfying(server -> {
                    assertThat(server.getAgentKeyHash())
                            .hasSize(64)
                            .doesNotContain(rawKey);
                    assertThat(server.getStatus()).isEqualTo(ServerStatus.DOWN);
                    assertThat(server.getLastHeartbeatAt()).isNull();
                });
    }

    @Test
    void rejectsDuplicateHostnameWithConflict() throws Exception {
        String request = """
                {
                  "hostname": "duplicate-server",
                  "ipAddress": "192.0.2.21",
                  "osName": "Linux"
                }
                """;

        mockMvc.perform(post("/api/v1/agents/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/agents/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value(
                        "A server with hostname 'duplicate-server' is already registered"))
                .andExpect(jsonPath("$.path").value("/api/v1/agents/register"))
                .andExpect(jsonPath("$.requestId").isNotEmpty())
                .andExpect(jsonPath("$.agentApiKey").doesNotExist());
    }

    @Test
    void rejectsInvalidRegistrationRequest() throws Exception {
        mockMvc.perform(post("/api/v1/agents/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "hostname": " ",
                                  "ipAddress": "",
                                  "osName": null
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Request validation failed"))
                .andExpect(jsonPath("$.validationErrors.hostname").value("hostname is required"))
                .andExpect(jsonPath("$.validationErrors.ipAddress").value("ipAddress is required"))
                .andExpect(jsonPath("$.validationErrors.osName").value("osName is required"));
    }
}
