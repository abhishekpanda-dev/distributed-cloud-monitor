package com.monitoringplatform.agent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class MonitoringAgent {
    private static final Logger LOGGER = LoggerFactory.getLogger(MonitoringAgent.class);

    private final MetricsCollector metricsCollector;
    private final HeartbeatPayloadFactory payloadFactory;
    private final HeartbeatClient heartbeatClient;
    private final ScheduledExecutorService scheduler;
    private final long intervalSeconds;

    public MonitoringAgent(
            MetricsCollector metricsCollector,
            HeartbeatPayloadFactory payloadFactory,
            HeartbeatClient heartbeatClient,
            ScheduledExecutorService scheduler,
            long intervalSeconds
    ) {
        this.metricsCollector = metricsCollector;
        this.payloadFactory = payloadFactory;
        this.heartbeatClient = heartbeatClient;
        this.scheduler = scheduler;
        this.intervalSeconds = intervalSeconds;
    }

    public void start() {
        scheduler.scheduleWithFixedDelay(this::collectAndSend, 0, intervalSeconds, TimeUnit.SECONDS);
    }

    public void stop() {
        scheduler.shutdown();
    }

    private void collectAndSend() {
        try {
            HeartbeatPayload payload = payloadFactory.create(metricsCollector.collect());
            int statusCode = heartbeatClient.send(payload);
            if (statusCode >= 200 && statusCode < 300) {
                LOGGER.info("Heartbeat sent successfully for host {}", payload.hostname());
            } else {
                LOGGER.warn("Heartbeat rejected for host {} with HTTP status {}",
                        payload.hostname(), statusCode);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOGGER.warn("Heartbeat interrupted");
        } catch (IOException | RuntimeException exception) {
            LOGGER.warn("Heartbeat failed; the agent will retry on the next interval: {}",
                    exception.getMessage());
        }
    }
}
