package com.monitoringplatform.server.repository;

import com.monitoringplatform.server.domain.MonitoredServer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

public interface MonitoredServerRepository extends JpaRepository<MonitoredServer, UUID>,
        JpaSpecificationExecutor<MonitoredServer> {

    Optional<MonitoredServer> findByHostnameAndActiveTrue(String hostname);

    default Optional<MonitoredServer> findByHostname(String hostname) {
        return findByHostnameAndActiveTrue(hostname);
    }

    Optional<MonitoredServer> findFirstByHostnameOrderByRegisteredAtDesc(String hostname);

    boolean existsByHostnameAndActiveTrue(String hostname);

    Optional<MonitoredServer> findByIdAndActiveTrue(UUID id);

    boolean existsByIdAndActiveTrue(UUID id);

    long countByActiveTrue();

    long countByActiveTrueAndStatus(com.monitoringplatform.server.domain.ServerStatus status);

    List<MonitoredServer> findAllByActiveTrue();
}
