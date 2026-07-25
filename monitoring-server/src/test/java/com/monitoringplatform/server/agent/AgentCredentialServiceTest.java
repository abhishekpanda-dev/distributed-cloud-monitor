package com.monitoringplatform.server.agent;

import org.junit.jupiter.api.Test;

import java.security.SecureRandom;

import static org.assertj.core.api.Assertions.assertThat;

class AgentCredentialServiceTest {

    private final AgentCredentialService credentialService =
            new AgentCredentialService(new SecureRandom());

    @Test
    void generatedCredentialMatchesItsStoredHash() {
        AgentCredentialService.AgentCredential credential = credentialService.generate();

        assertThat(credentialService.matches(credential.rawKey(), credential.hash())).isTrue();
        assertThat(credentialService.matches("agent_invalid", credential.hash())).isFalse();
        assertThat(credentialService.matches(null, credential.hash())).isFalse();
    }
}
