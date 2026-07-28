package com.monitoringplatform.server.error;

import com.monitoringplatform.server.agent.DuplicateHostnameException;
import com.monitoringplatform.server.alert.AlertNotFoundException;
import com.monitoringplatform.server.heartbeat.AgentIdentityMismatchException;
import com.monitoringplatform.server.heartbeat.ServerNotFoundException;
import com.monitoringplatform.server.metrics.LatestMetricsNotFoundException;
import com.monitoringplatform.server.security.InvalidAgentKeyException;
import com.monitoringplatform.server.observability.MonitoringMetrics;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import jakarta.validation.ConstraintViolationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private final MonitoringMetrics metrics;

    public GlobalExceptionHandler(MonitoringMetrics metrics) {
        this.metrics = metrics;
    }

    @ExceptionHandler(DuplicateHostnameException.class)
    public ResponseEntity<ApiErrorResponse> handleDuplicateHostname(
            DuplicateHostnameException exception,
            HttpServletRequest request
    ) {
        return buildResponse(HttpStatus.CONFLICT, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(InvalidAgentKeyException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidAgentKey(
            InvalidAgentKeyException exception,
            HttpServletRequest request
    ) {
        return buildResponse(HttpStatus.UNAUTHORIZED, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(ServerNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleServerNotFound(
            ServerNotFoundException exception,
            HttpServletRequest request
    ) {
        return buildResponse(HttpStatus.NOT_FOUND, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(AlertNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleAlertNotFound(
            AlertNotFoundException exception, HttpServletRequest request) {
        return buildResponse(HttpStatus.NOT_FOUND, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler({IllegalArgumentException.class, ConstraintViolationException.class,
            MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiErrorResponse> handleBadRequest(
            Exception exception, HttpServletRequest request) {
        return buildResponse(HttpStatus.BAD_REQUEST, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(LatestMetricsNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleLatestMetricsNotFound(
            LatestMetricsNotFoundException exception,
            HttpServletRequest request
    ) {
        return buildResponse(HttpStatus.NOT_FOUND, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(AgentIdentityMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleIdentityMismatch(
            AgentIdentityMismatchException exception,
            HttpServletRequest request
    ) {
        return buildResponse(HttpStatus.FORBIDDEN, exception.getMessage(), request, Map.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(
            MethodArgumentNotValidException exception,
            HttpServletRequest request
    ) {
        metrics.validationFailed();
        Map<String, String> validationErrors = new LinkedHashMap<>();
        for (FieldError fieldError : exception.getBindingResult().getFieldErrors()) {
            validationErrors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "Request validation failed",
                request,
                validationErrors
        );
    }

    private ResponseEntity<ApiErrorResponse> buildResponse(
            HttpStatus status,
            String message,
            HttpServletRequest request,
            Map<String, String> validationErrors
    ) {
        String requestId = request.getHeader("X-Request-Id");
        if (requestId == null || requestId.isBlank()) {
            requestId = UUID.randomUUID().toString();
        }

        ApiErrorResponse body = new ApiErrorResponse(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                message,
                request.getRequestURI(),
                requestId,
                validationErrors
        );
        return ResponseEntity.status(status).body(body);
    }
}
