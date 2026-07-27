package com.monitoringplatform.server.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "monitored_servers")
public class MonitoredServer {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(nullable = false, unique = true)
    private String hostname;

    @Column(name = "ip_address", nullable = false)
    private String ipAddress;

    @Column(name = "os_name", nullable = false)
    private String osName;

    @Column(name = "registered_at", nullable = false)
    private Instant registeredAt;

    @Column(name = "last_heartbeat_at")
    private Instant lastHeartbeatAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ServerStatus status;

    @Column(name = "agent_key_hash", nullable = false)
    private String agentKeyHash;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "deregistered_at")
    private Instant deregisteredAt;

    protected MonitoredServer() {
    }

    public MonitoredServer(
            String hostname,
            String ipAddress,
            String osName,
            Instant registeredAt,
            ServerStatus status,
            String agentKeyHash
    ) {
        this.hostname = requireText(hostname, "hostname");
        this.ipAddress = requireText(ipAddress, "ipAddress");
        this.osName = requireText(osName, "osName");
        this.registeredAt = Objects.requireNonNull(registeredAt, "registeredAt must not be null");
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.agentKeyHash = requireText(agentKeyHash, "agentKeyHash");
    }

    public UUID getId() {
        return id;
    }

    public String getHostname() {
        return hostname;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public String getOsName() {
        return osName;
    }

    public Instant getRegisteredAt() {
        return registeredAt;
    }

    public Instant getLastHeartbeatAt() {
        return lastHeartbeatAt;
    }

    public ServerStatus getStatus() {
        return status;
    }

    public String getAgentKeyHash() {
        return agentKeyHash;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getDeregisteredAt() {
        return deregisteredAt;
    }

    public void deregister(Instant at) {
        active = false;
        deregisteredAt = Objects.requireNonNull(at, "at must not be null");
        status = ServerStatus.DOWN;
    }

    public void recordHeartbeat(Instant receivedAt) {
        this.lastHeartbeatAt = Objects.requireNonNull(receivedAt, "receivedAt must not be null");
        this.status = ServerStatus.UP;
    }

    public void markOffline() {
        this.status = ServerStatus.DOWN;
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        return value;
    }
}
