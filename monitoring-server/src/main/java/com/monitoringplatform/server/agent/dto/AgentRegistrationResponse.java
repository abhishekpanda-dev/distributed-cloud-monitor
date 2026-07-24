package com.monitoringplatform.server.agent.dto;

import java.util.UUID;

public record AgentRegistrationResponse(
        UUID serverId,
        String hostname,
        String agentApiKey
) {
}
