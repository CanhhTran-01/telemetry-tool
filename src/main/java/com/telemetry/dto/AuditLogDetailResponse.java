package com.telemetry.dto;

import tools.jackson.databind.JsonNode;

public record AuditLogDetailResponse(
        AuditLogResponse log, JsonNode changedFields, JsonNode changes, JsonNode context) {}
