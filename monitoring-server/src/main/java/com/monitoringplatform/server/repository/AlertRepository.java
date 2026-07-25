package com.monitoringplatform.server.repository;

import com.monitoringplatform.server.domain.Alert;
import com.monitoringplatform.server.domain.AlertStatus;
import com.monitoringplatform.server.domain.AlertType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AlertRepository extends JpaRepository<Alert, UUID> {

    Optional<Alert> findFirstByServerIdAndTypeInAndStatusIn(
            UUID serverId, List<AlertType> types, List<AlertStatus> statuses);

    List<Alert> findAllByStatusOrderByCreatedAtDesc(AlertStatus status);

    List<Alert> findAllByStatusInOrderByCreatedAtDesc(List<AlertStatus> statuses);

    List<Alert> findAllByOrderByCreatedAtDesc();

    List<Alert> findAllByServerIdOrderByCreatedAtDesc(UUID serverId);
}
