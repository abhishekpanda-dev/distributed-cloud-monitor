package com.monitoringplatform.server.metrics;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.monitoringplatform.server.metrics.dto.LatestMetricsResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static com.monitoringplatform.server.auth.AuthTestSupport.*;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class LatestMetricsIntegrationTest {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
                    .withExposedPorts(6379);

    @DynamicPropertySource
    static void redisProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StringRedisTemplate redisTemplate;
    private String token;

    @BeforeEach
    void authenticate() throws Exception {
        token = login(mockMvc);
    }

    @Test
    void acceptedHeartbeatWritesCacheWithSixtySecondTtl() throws Exception {
        RegisteredAgent agent = register("cache-write-host");

        submitHeartbeat(agent, 31.5);

        String key = LatestMetricsCache.key(agent.serverId());
        String cached = redisTemplate.opsForValue().get(key);
        assertThat(cached).isNotBlank();
        assertThat(objectMapper.readValue(cached, LatestMetricsResponse.class).cpuUsage())
                .isEqualTo(31.5);
        assertThat(redisTemplate.getExpire(key))
                .isBetween(50L, 60L);
    }

    @Test
    void endpointReadsRedisBeforePostgres() throws Exception {
        RegisteredAgent agent = register("cache-read-host");
        submitHeartbeat(agent, 20.0);
        LatestMetricsResponse cachedOverride = new LatestMetricsResponse(
                UUID.randomUUID(),
                agent.serverId(),
                77.7,
                66.6,
                55.5,
                Instant.parse("2026-07-25T11:00:00Z"),
                Instant.parse("2026-07-25T11:00:01Z")
        );
        redisTemplate.opsForValue().set(
                LatestMetricsCache.key(agent.serverId()),
                objectMapper.writeValueAsString(cachedOverride),
                Duration.ofSeconds(60)
        );

        mockMvc.perform(get("/api/v1/servers/{id}/metrics/latest", agent.serverId())
                        .with(bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cpuUsage").value(77.7))
                .andExpect(jsonPath("$.memoryUsage").value(66.6));
    }

    @Test
    void cacheMissFallsBackToDatabaseAndRepopulatesRedis() throws Exception {
        RegisteredAgent agent = register("database-fallback-host");
        submitHeartbeat(agent, 42.25);
        String key = LatestMetricsCache.key(agent.serverId());
        redisTemplate.delete(key);

        mockMvc.perform(get("/api/v1/servers/{id}/metrics/latest", agent.serverId())
                        .with(bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serverId").value(agent.serverId().toString()))
                .andExpect(jsonPath("$.cpuUsage").value(42.25));

        assertThat(redisTemplate.opsForValue().get(key)).isNotBlank();
    }

    @Test
    void missingServerOrHeartbeatReturnsNotFound() throws Exception {
        mockMvc.perform(get(
                        "/api/v1/servers/{id}/metrics/latest", UUID.randomUUID())
                        .with(bearer(token)))
                .andExpect(status().isNotFound());

        RegisteredAgent agent = register("no-heartbeat-host");
        mockMvc.perform(get("/api/v1/servers/{id}/metrics/latest", agent.serverId())
                        .with(bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(
                        "No heartbeat metrics exist for monitored server '"
                                + agent.serverId() + "'"));
    }

    private RegisteredAgent register(String hostname) throws Exception {
        String response = mockMvc.perform(post("/api/v1/agents/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "hostname": "%s",
                                  "ipAddress": "192.0.2.70",
                                  "osName": "Linux"
                                }
                                """.formatted(hostname)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        var json = objectMapper.readTree(response);
        return new RegisteredAgent(
                UUID.fromString(json.get("serverId").asText()),
                json.get("agentApiKey").asText(),
                hostname
        );
    }

    private void submitHeartbeat(RegisteredAgent agent, double cpuUsage) throws Exception {
        mockMvc.perform(post("/api/v1/agents/{id}/heartbeats", agent.serverId())
                        .header("X-Agent-Key", agent.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "hostname": "%s",
                                  "osName": "Linux",
                                  "cpuUsage": %s,
                                  "memoryUsage": 50.0,
                                  "diskUsage": 40.0,
                                  "recordedAt": "2026-07-25T10:00:00Z"
                                }
                                """.formatted(agent.hostname(), cpuUsage)))
                .andExpect(status().isCreated());
    }

    private record RegisteredAgent(UUID serverId, String apiKey, String hostname) {
    }
}
