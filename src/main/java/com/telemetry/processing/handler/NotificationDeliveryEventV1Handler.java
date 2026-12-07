package com.telemetry.processing.handler;

import com.telemetry.entity.NotificationDeliveryLog;
import com.telemetry.entity.RawEvent;
import com.telemetry.processing.EventHandler;
import com.telemetry.processing.EventPayloadException;
import com.telemetry.service.NotificationDeliveryLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class NotificationDeliveryEventV1Handler implements EventHandler {
    public static final String EVENT_TYPE = "notification.delivery";
    public static final int SCHEMA_VERSION = 1;

    private final ObjectMapper objectMapper;
    private final NotificationDeliveryLogService deliveryLogService;

    @Override
    public String getEventTypeAndSchemaVersion() {
        return EventHandler.keyFor(EVENT_TYPE, SCHEMA_VERSION);
    }

    @Override
    public void handle(RawEvent event) {
        NotificationPayload payload;
        try {
            payload = objectMapper
                    .readerFor(NotificationPayload.class)
                    .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .readValue(event.getPayload());
        } catch (JacksonException exception) {
            throw new EventPayloadException("Payload does not match notification.delivery schema version 1", exception);
        }

        validate(event, payload);

        deliveryLogService.recordIfAbsent(NotificationDeliveryLog.builder()
                .eventId(event.getEventId())
                .source(event.getSource())
                .traceId(event.getTraceId())
                .channel(payload.channel())
                .templateType(payload.templateType())
                .status(payload.status())
                .notificationId(scalarText(payload.notificationId(), "notificationId"))
                .admissionId(scalarText(payload.admissionId(), "admissionId"))
                .studentId(scalarText(payload.studentId(), "studentId"))
                .userId(scalarText(payload.userId(), "userId"))
                .attemptNumber(payload.attemptNumber())
                .trigger(payload.trigger())
                .willRetry(payload.willRetry())
                .nextRetryAt(payload.nextRetryAt())
                .errorCode(payload.errorCode())
                .occurredAt(event.getOccurredAt())
                .build());
    }

    private void validate(RawEvent event, NotificationPayload payload) {
        checkRequired("source", event.getSource(), 100);
        checkLength("traceId", event.getTraceId(), 100);
        checkRequired("channel", payload.channel());
        checkRequired("templateType", payload.templateType(), 100);
        checkRequired("status", payload.status());
        checkLength("errorCode", payload.errorCode(), 100);

        scalarText(payload.notificationId(), "notificationId");
        scalarText(payload.admissionId(), "admissionId");
        scalarText(payload.studentId(), "studentId");
        scalarText(payload.userId(), "userId");

        if (payload.attemptNumber() != null && payload.attemptNumber() < 1) {
            throw new EventPayloadException("notification.delivery attemptNumber must be at least 1");
        }
    }

    private String scalarText(JsonNode value, String field) {
        if (value == null || value.isNull()) return null;
        if (!(value.isString() || value.isNumber())) {
            throw new EventPayloadException("notification.delivery " + field + " must be a string or number");
        }
        String text = value.asString();
        checkLength(field, text, 100);
        return text;
    }

    private void checkRequired(String field, String value, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new EventPayloadException("notification.delivery payload requires " + field);
        }
        checkLength(field, value, maxLength);
    }

    private void checkRequired(String field, Object value) {
        if (value == null) throw new EventPayloadException("notification.delivery payload requires " + field);
    }

    private void checkLength(String field, String value, int maxLength) {
        if (value != null && value.length() > maxLength) {
            throw new EventPayloadException("notification.delivery " + field + " exceeds its maximum length");
        }
    }

    private record NotificationPayload(
            NotificationDeliveryLog.Channel channel,
            String templateType,
            NotificationDeliveryLog.Status status,
            JsonNode notificationId,
            JsonNode admissionId,
            JsonNode studentId,
            JsonNode userId,
            Integer attemptNumber,
            NotificationDeliveryLog.Trigger trigger,
            Boolean willRetry,
            java.time.Instant nextRetryAt,
            String errorCode) {}
}
