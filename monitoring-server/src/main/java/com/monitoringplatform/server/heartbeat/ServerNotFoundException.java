package com.monitoringplatform.server.heartbeat;

import java.util.UUID;

public class ServerNotFoundException extends RuntimeException {

    public ServerNotFoundException(UUID serverId) {
        super("Monitored server '" + serverId + "' was not found");
    }
}
