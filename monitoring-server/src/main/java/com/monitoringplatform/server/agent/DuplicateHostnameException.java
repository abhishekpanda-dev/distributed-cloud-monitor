package com.monitoringplatform.server.agent;

public class DuplicateHostnameException extends RuntimeException {

    public DuplicateHostnameException(String hostname) {
        super("A server with hostname '" + hostname + "' is already registered");
    }
}
