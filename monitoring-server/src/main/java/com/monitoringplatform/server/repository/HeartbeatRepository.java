package com.monitoringplatform.server.repository;

import com.monitoringplatform.server.domain.Heartbeat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface HeartbeatRepository extends JpaRepository<Heartbeat, UUID> {

    Optional<Heartbeat> findFirstByServerIdOrderByReceivedAtDesc(UUID serverId);

    Page<Heartbeat> findByServerIdAndRecordedAtBetween(
            UUID serverId, Instant from, Instant to, Pageable pageable);
}
