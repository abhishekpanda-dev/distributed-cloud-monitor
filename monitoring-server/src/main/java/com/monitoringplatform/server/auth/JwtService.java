package com.monitoringplatform.server.auth;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;

@Service
public class JwtService {
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();
    private final byte[] secret;
    private final Duration expiration;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public JwtService(
            @Value("${monitoring.security.jwt-secret}") String secret,
            @Value("${monitoring.security.jwt-expiration}") Duration expiration,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        if (secret == null || secret.length() < 32) {
            throw new IllegalArgumentException("JWT secret must contain at least 32 characters");
        }
        if (expiration.isNegative() || expiration.isZero()) {
            throw new IllegalArgumentException("JWT expiration must be positive");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.expiration = expiration;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public IssuedToken issue(String username) {
        Instant issuedAt = Instant.now(clock);
        Instant expiresAt = issuedAt.plus(expiration);
        String header = encodeJson(Map.of("alg", "HS256", "typ", "JWT"));
        String payload = encodeJson(Map.of(
                "sub", username, "role", "ADMIN",
                "iat", issuedAt.getEpochSecond(), "exp", expiresAt.getEpochSecond()));
        String content = header + "." + payload;
        return new IssuedToken(content + "." + sign(content), expiresAt);
    }

    public String validateAndGetSubject(String token) {
        try {
            String[] parts = token.split("\\.", -1);
            if (parts.length != 3) throw new InvalidJwtException("Invalid token");
            String content = parts[0] + "." + parts[1];
            if (!MessageDigest.isEqual(
                    sign(content).getBytes(StandardCharsets.US_ASCII),
                    parts[2].getBytes(StandardCharsets.US_ASCII))) {
                throw new InvalidJwtException("Invalid token");
            }
            JsonNode header = objectMapper.readTree(DECODER.decode(parts[0]));
            JsonNode claims = objectMapper.readTree(DECODER.decode(parts[1]));
            if (!"HS256".equals(header.path("alg").asText())) {
                throw new InvalidJwtException("Invalid token");
            }
            String subject = claims.path("sub").asText();
            long expiresAt = claims.path("exp").asLong(Long.MIN_VALUE);
            if (subject.isBlank() || expiresAt == Long.MIN_VALUE) {
                throw new InvalidJwtException("Invalid token");
            }
            if (!Instant.now(clock).isBefore(Instant.ofEpochSecond(expiresAt))) {
                throw new InvalidJwtException("Token has expired");
            }
            return subject;
        } catch (InvalidJwtException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new InvalidJwtException("Invalid token");
        }
    }

    private String encodeJson(Map<String, Object> value) {
        try {
            return ENCODER.encodeToString(objectMapper.writeValueAsBytes(value));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not create token", exception);
        }
    }

    private String sign(String content) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return ENCODER.encodeToString(mac.doFinal(content.getBytes(StandardCharsets.US_ASCII)));
        } catch (Exception exception) {
            throw new IllegalStateException("Could not sign token", exception);
        }
    }

    public record IssuedToken(String value, Instant expiresAt) {
    }
}
