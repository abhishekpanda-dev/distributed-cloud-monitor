package com.monitoringplatform.server.heartbeat;

public class AgentIdentityMismatchException extends RuntimeException {

    public AgentIdentityMismatchException() {
        super("Heartbeat identity does not match the authenticated server");
    }
}
