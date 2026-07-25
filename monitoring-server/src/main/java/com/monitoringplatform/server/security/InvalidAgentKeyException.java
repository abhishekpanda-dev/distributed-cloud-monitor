package com.monitoringplatform.server.security;

public class InvalidAgentKeyException extends RuntimeException {

    public InvalidAgentKeyException() {
        super("A valid agent API key is required");
    }
}
