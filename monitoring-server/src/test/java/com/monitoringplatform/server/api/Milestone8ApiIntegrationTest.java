package com.monitoringplatform.server.api;

import com.monitoringplatform.server.domain.*;
import com.monitoringplatform.server.repository.AlertRepository;
import com.monitoringplatform.server.repository.HeartbeatRepository;
import com.monitoringplatform.server.repository.MonitoredServerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import java.time.Instant;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static com.monitoringplatform.server.auth.AuthTestSupport.*;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class Milestone8ApiIntegrationTest {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mockMvc;
    @Autowired MonitoredServerRepository servers;
    @Autowired HeartbeatRepository heartbeats;
    @Autowired AlertRepository alerts;

    private MonitoredServer server;
    private Alert alert;
    private String token;
    private final Instant base = Instant.parse("2026-01-02T03:04:05Z");

    @BeforeEach
    void setUp() throws Exception {
        token = login(mockMvc);
        alerts.deleteAll();
        heartbeats.deleteAll();
        servers.deleteAll();
        server = servers.saveAndFlush(new MonitoredServer(
                "m8-host", "192.0.2.80", "Linux", base, ServerStatus.DOWN, "hash"));
        heartbeats.save(new Heartbeat(server, 10, 20, 30, base.plusSeconds(10), base.plusSeconds(11)));
        heartbeats.save(new Heartbeat(server, 40, 50, 60, base.plusSeconds(20), base.plusSeconds(21)));
        alert = alerts.saveAndFlush(new Alert(server, AlertType.HIGH_CPU,
                AlertSeverity.WARNING, "CPU warning", AlertStatus.OPEN, base.plusSeconds(30)));
    }

    @Test
    void listsGetsAndSoftDeregistersServersWithoutDeletingHistory() throws Exception {
        mockMvc.perform(get("/api/v1/servers").with(bearer(token)).param("page", "0").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(server.getId().toString()))
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/v1/servers/{id}", server.getId()).with(bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hostname").value("m8-host"));

        mockMvc.perform(delete("/api/v1/servers/{id}", server.getId()).with(bearer(token)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/servers/{id}", server.getId()).with(bearer(token)))
                .andExpect(status().isNotFound());

        assertThat(heartbeats.count()).isEqualTo(2);
        assertThat(alerts.count()).isEqualTo(1);
        assertThat(servers.findById(server.getId())).hasValueSatisfying(
                deregistered -> assertThat(deregistered.isActive()).isFalse());
    }

    @Test
    void filtersAndPaginatesMetricHistory() throws Exception {
        mockMvc.perform(get("/api/v1/servers/{id}/metrics/history", server.getId())
                        .with(bearer(token))
                        .param("from", base.plusSeconds(15).toString())
                        .param("to", base.plusSeconds(25).toString())
                        .param("page", "0").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].cpuUsage").value(40));
    }

    @Test
    void filtersGetsAndResolvesAlertsAndBuildsSummary() throws Exception {
        mockMvc.perform(get("/api/v1/alerts")
                        .with(bearer(token))
                        .param("serverId", server.getId().toString())
                        .param("type", "HIGH_CPU").param("severity", "WARNING")
                        .param("status", "OPEN").param("from", base.toString())
                        .param("to", base.plusSeconds(60).toString())
                        .param("page", "0").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(alert.getId().toString()));
        mockMvc.perform(get("/api/v1/alerts/{id}", alert.getId()).with(bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));
        mockMvc.perform(patch("/api/v1/alerts/{id}/resolve", alert.getId()).with(bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolvedAt").isNotEmpty());
        mockMvc.perform(get("/api/v1/dashboard/summary").with(bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalServers").value(1))
                .andExpect(jsonPath("$.downServers").value(1))
                .andExpect(jsonPath("$.activeAlerts").value(0));
    }

    @Test
    void rejectsInvalidRangesAndPagination() throws Exception {
        mockMvc.perform(get("/api/v1/servers/{id}/metrics/history", server.getId())
                        .with(bearer(token))
                        .param("from", base.plusSeconds(2).toString())
                        .param("to", base.toString()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/alerts").with(bearer(token)).param("size", "101"))
                .andExpect(status().isBadRequest());
    }
}
