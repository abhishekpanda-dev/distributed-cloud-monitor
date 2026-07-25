package com.monitoringplatform.server.security;

import com.monitoringplatform.server.agent.AgentCredentialService;
import com.monitoringplatform.server.domain.MonitoredServer;
import org.springframework.stereotype.Service;

@Service
public class AgentAuthenticationService {

    public static final String AGENT_KEY_HEADER = "X-Agent-Key";

    private final AgentCredentialService credentialService;

    public AgentAuthenticationService(AgentCredentialService credentialService) {
        this.credentialService = credentialService;
    }

    public void authenticate(MonitoredServer server, String presentedKey) {
        if (!credentialService.matches(presentedKey, server.getAgentKeyHash())) {
            throw new InvalidAgentKeyException();
        }
    }
}
