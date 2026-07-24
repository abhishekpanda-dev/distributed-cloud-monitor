package com.monitoringplatform.server.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "heartbeats")
public class Heartbeat {

    @Id
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "server_id", nullable = false)
    private MonitoredServer server;

    @Column(name = "cpu_usage", nullable = false)
    private double cpuUsage;

    @Column(name = "memory_usage", nullable = false)
    private double memoryUsage;

    @Column(name = "disk_usage", nullable = false)
    private double diskUsage;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    protected Heartbeat() {
    }

    public Heartbeat(
            MonitoredServer server,
            double cpuUsage,
            double memoryUsage,
            double diskUsage,
            Instant recordedAt,
            Instant receivedAt
    ) {
        this.server = Objects.requireNonNull(server, "server must not be null");
        this.cpuUsage = requirePercentage(cpuUsage, "cpuUsage");
        this.memoryUsage = requirePercentage(memoryUsage, "memoryUsage");
        this.diskUsage = requirePercentage(diskUsage, "diskUsage");
        this.recordedAt = Objects.requireNonNull(recordedAt, "recordedAt must not be null");
        this.receivedAt = Objects.requireNonNull(receivedAt, "receivedAt must not be null");
    }

    public UUID getId() {
        return id;
    }

    public MonitoredServer getServer() {
        return server;
    }

    public double getCpuUsage() {
        return cpuUsage;
    }

    public double getMemoryUsage() {
        return memoryUsage;
    }

    public double getDiskUsage() {
        return diskUsage;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    private static double requirePercentage(double value, String fieldName) {
        if (!Double.isFinite(value) || value < 0 || value > 100) {
            throw new IllegalArgumentException(fieldName + " must be between 0 and 100");
        }
        return value;
    }
}
