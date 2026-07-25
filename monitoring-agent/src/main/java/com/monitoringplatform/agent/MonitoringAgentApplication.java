package com.monitoringplatform.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

public final class MonitoringAgentApplication {
    private static final Duration CONNECTION_TIMEOUT = Duration.ofSeconds(5);

    private MonitoringAgentApplication() {
    }

    public static void main(String[] args) throws InterruptedException {
        AgentConfiguration configuration = AgentConfiguration.fromEnvironment();
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(CONNECTION_TIMEOUT)
                .build();
        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

        MonitoringAgent agent = new MonitoringAgent(
                new OshiMetricsCollector(),
                new HeartbeatPayloadFactory(configuration.hostname(), Clock.systemUTC()),
                new HeartbeatClient(
                        httpClient,
                        objectMapper,
                        configuration.monitoringServerUrl(),
                        configuration.apiKey()
                ),
                Executors.newSingleThreadScheduledExecutor(runnable -> {
                    Thread thread = new Thread(runnable, "heartbeat-scheduler");
                    thread.setDaemon(false);
                    return thread;
                }),
                configuration.heartbeatInterval().toSeconds()
        );

        Runtime.getRuntime().addShutdownHook(new Thread(agent::stop, "agent-shutdown"));
        agent.start();
        new CountDownLatch(1).await();
    }
}
