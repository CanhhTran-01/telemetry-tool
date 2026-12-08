package com.telemetry.dto;

public record AuditStatsResponse(long total, long success, long failedOrDenied) {}
