package com.monitoringplatform.server.server;

import com.monitoringplatform.server.api.PageResponse;
import com.monitoringplatform.server.domain.ServerStatus;
import com.monitoringplatform.server.server.dto.ServerResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@Validated
@RestController
@RequestMapping("/api/v1/servers")
@Tag(name = "Servers")
public class ServerController {
    private final ServerManagementService service;

    public ServerController(ServerManagementService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "List active registered servers")
    public PageResponse<ServerResponse> findAll(
            @RequestParam(required = false) ServerStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.from(service.findAll(status, page, size), ServerResponse::from);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an active registered server")
    public ServerResponse find(@PathVariable UUID id) {
        return ServerResponse.from(service.find(id));
    }

    @DeleteMapping("/{id}")
    @Operation(
            summary = "Soft-deregister a server",
            description = "Marks the server inactive and rejects future heartbeats. Metrics and alert history are retained. The inactive server is no longer returned by server management endpoints.",
            responses = {@ApiResponse(responseCode = "204", description = "Server deregistered"),
                    @ApiResponse(responseCode = "404", description = "Active server not found")})
    public ResponseEntity<Void> delete(
            @Parameter(description = "Active server identifier") @PathVariable UUID id) {
        service.deregister(id);
        return ResponseEntity.noContent().build();
    }
}
