package com.monitoringplatform.server.agent;

import com.monitoringplatform.server.agent.dto.AgentRegistrationRequest;
import com.monitoringplatform.server.agent.dto.AgentRegistrationResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/agents")
public class AgentRegistrationController {

    private final AgentRegistrationService registrationService;

    public AgentRegistrationController(AgentRegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AgentRegistrationResponse register(@Valid @RequestBody AgentRegistrationRequest request) {
        return registrationService.register(request);
    }
}
