package com.monitoringplatform.agent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.ConnectException;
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
            HeartbeatClient.HeartbeatSendResult result = heartbeatClient.send(payload);
            if (result.successful()) {
                LOGGER.info("Heartbeat sent successfully for host {}", payload.hostname());
            } else {
                logHttpFailure(result);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOGGER.warn("Heartbeat interrupted");
        } catch (IOException exception) {
            if (exception instanceof ConnectException) {
                LOGGER.warn(
                        "Heartbeat failed due to ConnectException. Server unreachable. "
                                + "Retrying in {} seconds.",
                        intervalSeconds
                );
            } else {
                LOGGER.warn("Heartbeat failed due to {}. Retrying in {} seconds.",
                        exception.getClass().getSimpleName(), intervalSeconds);
            }
        } catch (RuntimeException exception) {
            LOGGER.warn("Heartbeat failed due to {}. Retrying in {} seconds.",
                    exception.getClass().getSimpleName(), intervalSeconds);
        }
    }

    private void logHttpFailure(HeartbeatClient.HeartbeatSendResult result) {
        String reason = reasonPhrase(result.statusCode());
        if (result.safeResponseBody() == null) {
            LOGGER.warn("Heartbeat failed ({} {}). Retrying in {} seconds.",
                    result.statusCode(), reason, intervalSeconds);
        } else {
            LOGGER.warn("Heartbeat failed ({} {}). Response: {}. Retrying in {} seconds.",
                    result.statusCode(), reason, result.safeResponseBody(), intervalSeconds);
        }
    }

    private static String reasonPhrase(int statusCode) {
        return switch (statusCode) {
            case 400 -> "Bad Request";
            case 401 -> "Unauthorized";
            case 403 -> "Forbidden";
            case 404 -> "Not Found";
            case 408 -> "Request Timeout";
            case 429 -> "Too Many Requests";
            case 500 -> "Internal Server Error";
            case 502 -> "Bad Gateway";
            case 503 -> "Service Unavailable";
            case 504 -> "Gateway Timeout";
            default -> "HTTP Error";
        };
    }
}
