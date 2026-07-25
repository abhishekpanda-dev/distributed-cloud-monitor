package com.monitoringplatform.server.metrics;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.monitoringplatform.server.metrics.dto.LatestMetricsResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * Provides resilient Redis access for latest server metrics.
 */
@Component
public class LatestMetricsCache {
    static final String KEY_PREFIX = "latest:server:";

    private static final Logger LOGGER = LoggerFactory.getLogger(LatestMetricsCache.class);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final Duration ttl;

    public LatestMetricsCache(
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper,
            @Value("${monitoring.latest-metrics-cache-ttl:60s}") Duration ttl
    ) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.ttl = ttl;
    }

    /**
     * Reads and deserializes a cached response. Cache failures behave as misses.
     */
    public CacheLookup get(UUID serverId) {
        try {
            String value = redisTemplate.opsForValue().get(key(serverId));
            return value == null
                    ? CacheLookup.miss()
                    : CacheLookup.hit(
                            objectMapper.readValue(value, LatestMetricsResponse.class));
        } catch (JsonProcessingException exception) {
            LOGGER.warn("Latest metrics cache value was invalid for server {}: {}",
                    serverId, exception.getClass().getSimpleName());
            return CacheLookup.miss();
        } catch (RuntimeException exception) {
            LOGGER.warn("Latest metrics cache read failed for server {}: {}",
                    serverId, exception.getClass().getSimpleName());
            return CacheLookup.unavailable();
        }
    }

    /**
     * Caches latest metrics with the configured TTL. Failures do not affect persistence.
     */
    public void put(LatestMetricsResponse response) {
        try {
            redisTemplate.opsForValue().set(
                    key(response.serverId()),
                    objectMapper.writeValueAsString(response),
                    ttl
            );
        } catch (RuntimeException | JsonProcessingException exception) {
            LOGGER.warn("Latest metrics cache write failed for server {}: {}",
                    response.serverId(), exception.getClass().getSimpleName());
        }
    }

    static String key(UUID serverId) {
        return KEY_PREFIX + serverId;
    }

    /**
     * Distinguishes a successful cache miss from a failed Redis operation.
     */
    public record CacheLookup(
            Optional<LatestMetricsResponse> value,
            boolean redisAvailable
    ) {
        public static CacheLookup hit(LatestMetricsResponse value) {
            return new CacheLookup(Optional.of(value), true);
        }

        public static CacheLookup miss() {
            return new CacheLookup(Optional.empty(), true);
        }

        public static CacheLookup unavailable() {
            return new CacheLookup(Optional.empty(), false);
        }
    }
}
