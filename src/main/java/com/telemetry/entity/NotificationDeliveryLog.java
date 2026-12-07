package com.telemetry.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.*;

@Entity
@Table(name = "notification_delivery_logs")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class NotificationDeliveryLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Column(name = "source", nullable = false, length = 100)
    private String source;

    @Column(name = "trace_id", length = 100)
    private String traceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 20)
    private Channel channel;

    @Column(name = "template_type", nullable = false, length = 100)
    private String templateType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private Status status;

    @Column(name = "notification_id", length = 100)
    private String notificationId;

    @Column(name = "admission_id", length = 100)
    private String admissionId;

    @Column(name = "student_id", length = 100)
    private String studentId;

    @Column(name = "user_id", length = 100)
    private String userId;

    @Column(name = "attempt_number")
    private Integer attemptNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", length = 30)
    private Trigger trigger;

    @Column(name = "will_retry")
    private Boolean willRetry;

    @Column(name = "next_retry_at")
    private Instant nextRetryAt;

    @Column(name = "error_code", length = 100)
    private String errorCode;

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
    public enum Channel {
        EMAIL("Email");

        private final String label;
    }

    @AllArgsConstructor
    @Getter
    public enum Status {
        QUEUED("Đang chờ"),
        SENT("Đã gửi"),
        FAILED("Thất bại"),
        SKIPPED("Bỏ qua");

        private final String label;
    }

    @AllArgsConstructor
    @Getter
    public enum Trigger {
        INITIAL("Lần đầu"),
        SCHEDULED_RETRY("Thử lại theo lịch"),
        IMMEDIATE("Thử lại ngay");

        private final String label;
    }
}
