package com.monitoringplatform.server.alert;

import com.monitoringplatform.server.agent.AgentCredentialService;
import com.monitoringplatform.server.domain.AlertStatus;
import com.monitoringplatform.server.domain.MonitoredServer;
import com.monitoringplatform.server.domain.ServerStatus;
import com.monitoringplatform.server.repository.AlertRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static com.monitoringplatform.server.auth.AuthTestSupport.*;

@Testcontainers
@SpringBootTest(properties = "monitoring.offline-check-interval=24h")
@AutoConfigureMockMvc
class OfflineAlertLifecycleIntegrationTest {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private OfflineDetectionService offlineDetectionService;

    @Autowired
    private MonitoredServerRepository serverRepository;

    @Autowired
    private AlertRepository alertRepository;

    @Autowired
    private AgentCredentialService credentialService;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void offlineAlertIsCreatedOnceAndHeartbeatResolvesIt() throws Exception {
        String token = login(mockMvc);
        AgentCredentialService.AgentCredential credential = credentialService.generate();
        MonitoredServer server = new MonitoredServer(
                "offline-lifecycle-host",
                "192.0.2.60",
                "Linux",
                Instant.now().minusSeconds(180),
                ServerStatus.UP,
                credential.hash()
        );
        server.recordHeartbeat(Instant.now().minusSeconds(120));
        server = serverRepository.saveAndFlush(server);

        offlineDetectionService.detectOfflineServers();
        offlineDetectionService.detectOfflineServers();

        MonitoredServer offline = serverRepository.findById(server.getId()).orElseThrow();
        assertThat(offline.getStatus()).isEqualTo(ServerStatus.DOWN);
        assertThat(alertRepository.findAllByServerIdOrderByCreatedAtDesc(server.getId()))
                .singleElement()
                .satisfies(alert -> {
                    assertThat(alert.getStatus()).isEqualTo(AlertStatus.ACTIVE);
                    assertThat(alert.getResolvedAt()).isNull();
                });

        mockMvc.perform(post("/api/v1/agents/{id}/heartbeats", server.getId())
                        .header("X-Agent-Key", credential.rawKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "hostname": "offline-lifecycle-host",
                                  "osName": "Linux",
                                  "cpuUsage": 15.0,
                                  "memoryUsage": 40.0,
                                  "diskUsage": 25.0,
                                  "recordedAt": "2026-07-25T10:00:00Z"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.serverStatus").value("UP"));

        assertThat(serverRepository.findById(server.getId()).orElseThrow().getStatus())
                .isEqualTo(ServerStatus.UP);
        assertThat(alertRepository.findAllByServerIdOrderByCreatedAtDesc(server.getId()))
                .singleElement()
                .satisfies(alert -> {
                    assertThat(alert.getStatus()).isEqualTo(AlertStatus.RESOLVED);
                    assertThat(alert.getResolvedAt()).isNotNull();
                });

        mockMvc.perform(get("/api/v1/servers/{id}/alerts", server.getId())
                        .with(bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].serverId").value(server.getId().toString()))
                .andExpect(jsonPath("$[0].alertType").value("SERVER_OFFLINE"))
                .andExpect(jsonPath("$[0].status").value("RESOLVED"));

        mockMvc.perform(get("/api/v1/alerts").with(bearer(token))
                        .param("status", "RESOLVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].status").value("RESOLVED"));
    }
}
