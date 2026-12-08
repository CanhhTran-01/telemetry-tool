package com.telemetry.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.*;

@Entity
@Table(name = "eduhub_audit_logs")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Column(name = "source", nullable = false, length = 100)
    private String source;

    @Column(name = "trace_id", length = 100)
    private String traceId;

    @Column(name = "action", nullable = false, length = 200)
    private String action;

    @Enumerated(EnumType.STRING)
    @Column(name = "actor_type", nullable = false, length = 20)
    private ActorType actorType;

    @Column(name = "actor_user_id", length = 100)
    private String actorUserId;

    @Column(name = "actor_role", length = 100)
    private String actorRole;

    @Column(name = "entity_type", nullable = false, length = 100)
    private String entityType;

    @Column(name = "entity_id", length = 100)
    private String entityId;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, length = 20)
    private Outcome outcome;

    @Column(name = "reason_code", length = 100)
    private String reasonCode;

    @Lob
    @Column(name = "changed_fields")
    private String changedFields;

    @Lob
    @Column(name = "changes")
    private String changes;

    @Lob
    @Column(name = "context")
    private String context;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @PrePersist
    void onCreate() {
        if (receivedAt == null) receivedAt = Instant.now();
    }

    @AllArgsConstructor
    @Getter
    public enum Source {
        EDUHUB("Eduhub-system");

        private final String label;

        public static String labelFor(String source) {
            if (source == null) return null;
            String value = source.strip();
            for (Source known : values()) {
                if (known.name().equalsIgnoreCase(value) || known.label.equalsIgnoreCase(value)) return known.label;
            }
            return source;
        }
    }

    @AllArgsConstructor
    @Getter
    public enum ActorType {
        USER("Người dùng"),
        SYSTEM("Hệ thống"),
        UNKNOWN("Không xác định");

        private final String label;
    }

    @AllArgsConstructor
    @Getter
    public enum Outcome {
        SUCCESS("Thành công"),
        DENIED("Bị từ chối"),
        FAILED("Thất bại"),
        PARTIAL("Một phần"),
        SKIPPED("Bỏ qua");

        private final String label;
    }
}
