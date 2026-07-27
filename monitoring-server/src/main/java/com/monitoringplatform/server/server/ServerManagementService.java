package com.monitoringplatform.server.server;

import com.monitoringplatform.server.domain.MonitoredServer;
import com.monitoringplatform.server.domain.ServerStatus;
import com.monitoringplatform.server.heartbeat.ServerNotFoundException;
import com.monitoringplatform.server.repository.MonitoredServerRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class ServerManagementService {
    private final MonitoredServerRepository repository;
    private final Clock clock;

    public ServerManagementService(MonitoredServerRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<MonitoredServer> findAll(ServerStatus status, int page, int size) {
        Specification<MonitoredServer> specification =
                (root, query, cb) -> cb.isTrue(root.get("active"));
        if (status != null) {
            specification = specification.and(
                    (root, query, cb) -> cb.equal(root.get("status"), status));
        }
        return repository.findAll(specification,
                PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "hostname")));
    }

    @Transactional(readOnly = true)
    public MonitoredServer find(UUID id) {
        return repository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new ServerNotFoundException(id));
    }

    /**
     * Soft-deregisters a server. Heartbeats and alerts remain queryable in the database;
     * the server is excluded from management APIs and can no longer submit heartbeats.
     */
    @Transactional
    public void deregister(UUID id) {
        find(id).deregister(Instant.now(clock));
    }
}
