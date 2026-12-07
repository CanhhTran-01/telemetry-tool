package com.telemetry.processing.handler;

import com.telemetry.entity.EduhubAuditLog;
import com.telemetry.entity.RawEvent;
import com.telemetry.processing.EventHandler;
import com.telemetry.processing.EventPayloadException;
import com.telemetry.service.EduhubAuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class EduhubAuditEventV1Handler implements EventHandler {
    public static final String EVENT_TYPE = "eduhub.audit";
    public static final int SCHEMA_VERSION = 1;

    private final ObjectMapper objectMapper;
    private final EduhubAuditLogService auditLogService;

    @Override
    public String getEventTypeAndSchemaVersion() {
        return EventHandler.keyFor(EVENT_TYPE, SCHEMA_VERSION);
    }

    @Override
    public void handle(RawEvent event) {
        AuditPayload payload;
        try {
            payload = objectMapper
                    .readerFor(AuditPayload.class)
                    .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .readValue(event.getPayload());
        } catch (JacksonException exception) {
            throw new EventPayloadException("Payload does not match eduhub.audit schema version 1", exception);
        }

        validate(event, payload);
        auditLogService.recordIfAbsent(EduhubAuditLog.builder()
                .eventId(event.getEventId())
                .source(event.getSource())
                .traceId(event.getTraceId())
                .action(payload.action())
                .actorType(payload.actorType())
                .actorUserId(optionalScalarText(payload.actorUserId(), "actorUserId"))
                .actorRole(payload.actorRole())
                .entityType(payload.entityType())
                .entityId(payload.entityId())
                .outcome(payload.outcome())
                .reasonCode(payload.reasonCode())
                .changedFields(json(payload.changedFields()))
                .changes(json(payload.changes()))
                .context(json(payload.context()))
                .occurredAt(event.getOccurredAt())
                .build());
    }

    private void validate(RawEvent event, AuditPayload payload) {
        checkRequired("source", event.getSource(), 100);
        checkLength("traceId", event.getTraceId(), 100);
        checkRequired("action", payload.action(), 200);
        checkRequired("actorType", payload.actorType());
        checkRequired("entityType", payload.entityType(), 100);
        checkRequired("outcome", payload.outcome());
        checkLength("actorRole", payload.actorRole(), 100);
        checkLength("entityId", payload.entityId(), 100);
        checkLength("reasonCode", payload.reasonCode(), 100);

        if (payload.actorType() == EduhubAuditLog.ActorType.USER) {
            scalarText(payload.actorUserId(), "actorUserId");
        }

        validateChangedFields(payload.changedFields());
        validateObject("changes", payload.changes());
        validateObject("context", payload.context());
    }

    private void validateChangedFields(JsonNode changedFields) {
        if (changedFields == null || changedFields.isNull()) return;
        if (!changedFields.isArray()) {
            throw new EventPayloadException("eduhub.audit changedFields must be an array");
        }
        for (JsonNode field : changedFields) {
            if (!field.isString()
                    || field.asString().isBlank()
                    || field.asString().length() > 100) {
                throw new EventPayloadException("eduhub.audit changedFields must contain non-blank field names");
            }
        }
    }

    private void validateObject(String field, JsonNode value) {
        if (value != null && !value.isNull() && !value.isObject()) {
            throw new EventPayloadException("eduhub.audit " + field + " must be an object");
        }
    }

    private String scalarText(JsonNode value, String field) {
        if (value == null || value.isNull() || !(value.isString() || value.isNumber())) {
            throw new EventPayloadException("eduhub.audit " + field + " must be a string or number");
        }
        String text = value.asString();
        checkRequired(field, text, 100);
        return text;
    }

    private String optionalScalarText(JsonNode value, String field) {
        return value == null || value.isNull() ? null : scalarText(value, field);
    }

    private String json(JsonNode value) {
        return value == null || value.isNull() ? null : value.toString();
    }

    private void checkRequired(String field, String value, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new EventPayloadException("eduhub.audit payload requires " + field);
        }
        checkLength(field, value, maxLength);
    }

    private void checkRequired(String field, Object value) {
        if (value == null) throw new EventPayloadException("eduhub.audit payload requires " + field);
    }

    private void checkLength(String field, String value, int maxLength) {
        if (value != null && value.length() > maxLength) {
            throw new EventPayloadException("eduhub.audit " + field + " exceeds its maximum length");
        }
    }

    private record AuditPayload(
            String action,
            EduhubAuditLog.ActorType actorType,
            JsonNode actorUserId,
            String actorRole,
            String entityType,
            String entityId,
            EduhubAuditLog.Outcome outcome,
            String reasonCode,
            JsonNode changedFields,
            JsonNode changes,
            JsonNode context) {}
}