package com.monitoringplatform.server.agent;

import com.monitoringplatform.server.agent.dto.AgentRegistrationRequest;
import com.monitoringplatform.server.agent.dto.AgentRegistrationResponse;
import com.monitoringplatform.server.domain.MonitoredServer;
import com.monitoringplatform.server.domain.ServerStatus;
import com.monitoringplatform.server.repository.MonitoredServerRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

@Service
public class AgentRegistrationService {

    private final MonitoredServerRepository serverRepository;
    private final AgentCredentialService credentialService;
    private final Clock clock;

    public AgentRegistrationService(
            MonitoredServerRepository serverRepository,
            AgentCredentialService credentialService,
            Clock clock
    ) {
        this.serverRepository = serverRepository;
        this.credentialService = credentialService;
        this.clock = clock;
    }

    public AgentRegistrationResponse register(AgentRegistrationRequest request) {
        String hostname = request.hostname().trim();
        if (serverRepository.existsByHostnameAndActiveTrue(hostname)) {
            throw new DuplicateHostnameException(hostname);
        }

        AgentCredentialService.AgentCredential credential = credentialService.generate();
        MonitoredServer server = new MonitoredServer(
                hostname,
                request.ipAddress().trim(),
                request.osName().trim(),
                Instant.now(clock),
                ServerStatus.DOWN,
                credential.hash()
        );

        try {
            MonitoredServer savedServer = serverRepository.saveAndFlush(server);
            return new AgentRegistrationResponse(
                    savedServer.getId(),
                    savedServer.getHostname(),
                    credential.rawKey()
            );
        } catch (DataIntegrityViolationException exception) {
            if (serverRepository.existsByHostnameAndActiveTrue(hostname)) {
                throw new DuplicateHostnameException(hostname);
            }
            throw exception;
        }
    }
}
