package com.telemetry.dto;

import com.telemetry.entity.AuditLog;
import com.telemetry.entity.AuditLog.ActorType;
import com.telemetry.entity.AuditLog.Outcome;
import com.telemetry.entity.AuditLog.Source;
import java.time.Instant;

public record AuditLogResponse(
        String eventId,
        String source,
        String sourceLabel,
        String traceId,
        String action,
        ActorType actorType,
        String actorTypeLabel,
        String actorUserId,
        String actorRole,
        String entityType,
        String entityId,
        Outcome outcome,
        String outcomeLabel,
        String reasonCode,
        Instant occurredAt,
        Instant receivedAt) {

    public static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(
                log.getEventId(),
                log.getSource(),
                Source.labelFor(log.getSource()),
                log.getTraceId(),
                log.getAction(),
                log.getActorType(),
                log.getActorType().getLabel(),
                log.getActorUserId(),
                log.getActorRole(),
                log.getEntityType(),
                log.getEntityId(),
                log.getOutcome(),
                log.getOutcome().getLabel(),
                log.getReasonCode(),
                log.getOccurredAt(),
                log.getReceivedAt());
    }
}
