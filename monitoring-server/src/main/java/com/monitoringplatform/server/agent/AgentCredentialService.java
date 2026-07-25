package com.monitoringplatform.server.agent;

import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class AgentCredentialService {

    private static final int KEY_BYTES = 32;
    private static final String KEY_PREFIX = "agent_";

    private final SecureRandom secureRandom;

    public AgentCredentialService(SecureRandom secureRandom) {
        this.secureRandom = secureRandom;
    }

    public AgentCredential generate() {
        byte[] randomBytes = new byte[KEY_BYTES];
        secureRandom.nextBytes(randomBytes);
        String rawKey = KEY_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        return new AgentCredential(rawKey, hash(rawKey));
    }

    public boolean matches(String rawKey, String storedHash) {
        if (rawKey == null || rawKey.isBlank() || storedHash == null || storedHash.isBlank()) {
            return false;
        }
        byte[] presentedHash = hash(rawKey).getBytes(StandardCharsets.US_ASCII);
        byte[] expectedHash = storedHash.getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(presentedHash, expectedHash);
    }

    String hash(String rawKey) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawKey.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    public record AgentCredential(String rawKey, String hash) {
    }
}
