package com.telemetry.controller;

import com.telemetry.dto.ApiResponse;
import com.telemetry.dto.AuditLogDetailResponse;
import com.telemetry.dto.AuditLogResponse;
import com.telemetry.dto.AuditStatsResponse;
import com.telemetry.dto.PageResponse;
import com.telemetry.entity.AuditLog.ActorType;
import com.telemetry.entity.AuditLog.Outcome;
import com.telemetry.service.AuditLogService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/audit-logs")
@RequiredArgsConstructor
@Validated
public class AuditLogController {
    private final AuditLogService auditLogService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AuditLogResponse>>> search(
            @RequestParam(required = false) Outcome outcome,
            @RequestParam(required = false) ActorType actorType,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "5") @Min(1) @Max(200) int size,
            HttpServletRequest request) {
        return ApiResponse.ok(auditLogService.search(outcome, actorType, q, page, size), request.getRequestURI())
                .toResponseEntity();
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<AuditStatsResponse>> stats(HttpServletRequest request) {
        return ApiResponse.ok(auditLogService.stats(), request.getRequestURI()).toResponseEntity();
    }

    @GetMapping("/{eventId}")
    public ResponseEntity<ApiResponse<AuditLogDetailResponse>> get(
            @PathVariable String eventId, HttpServletRequest request) {
        return ApiResponse.ok(auditLogService.get(eventId), request.getRequestURI())
                .toResponseEntity();
    }
}
