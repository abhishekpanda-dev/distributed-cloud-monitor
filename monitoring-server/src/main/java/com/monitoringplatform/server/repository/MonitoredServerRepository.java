package com.monitoringplatform.server.repository;

import com.monitoringplatform.server.domain.MonitoredServer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface MonitoredServerRepository extends JpaRepository<MonitoredServer, UUID> {

    Optional<MonitoredServer> findByHostname(String hostname);

    boolean existsByHostname(String hostname);
}
