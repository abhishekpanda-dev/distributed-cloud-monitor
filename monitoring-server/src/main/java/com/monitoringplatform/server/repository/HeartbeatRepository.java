package com.monitoringplatform.server.repository;

import com.monitoringplatform.server.domain.Heartbeat;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface HeartbeatRepository extends JpaRepository<Heartbeat, UUID> {

    Optional<Heartbeat> findFirstByServerIdOrderByReceivedAtDesc(UUID serverId);
}
