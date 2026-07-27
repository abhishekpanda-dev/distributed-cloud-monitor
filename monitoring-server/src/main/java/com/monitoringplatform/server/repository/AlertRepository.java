package com.monitoringplatform.server.repository;

import com.monitoringplatform.server.domain.Alert;
import com.monitoringplatform.server.domain.AlertStatus;
import com.monitoringplatform.server.domain.AlertType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AlertRepository extends JpaRepository<Alert, UUID>, JpaSpecificationExecutor<Alert> {

    Optional<Alert> findFirstByServerIdAndTypeInAndStatusIn(
            UUID serverId, List<AlertType> types, List<AlertStatus> statuses);

    List<Alert> findAllByStatusOrderByCreatedAtDesc(AlertStatus status);

    List<Alert> findAllByStatusInOrderByCreatedAtDesc(List<AlertStatus> statuses);

    List<Alert> findAllByOrderByCreatedAtDesc();

    List<Alert> findAllByServerIdOrderByCreatedAtDesc(UUID serverId);

    long countByStatusIn(List<AlertStatus> statuses);
}
