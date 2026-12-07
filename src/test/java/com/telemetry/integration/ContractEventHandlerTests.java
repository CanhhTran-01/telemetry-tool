package com.telemetry.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.telemetry.entity.AiToolCall;
import com.telemetry.entity.EduhubAuditLog;
import com.telemetry.entity.NotificationDeliveryLog;
import com.telemetry.entity.RawEvent;
import com.telemetry.processing.RawEventProcessor;
import com.telemetry.repository.AiToolCallRepository;
import com.telemetry.repository.EduhubAuditLogRepository;
import com.telemetry.repository.NotificationDeliveryLogRepository;
import com.telemetry.repository.RawEventRepository;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(
        properties = {
            "spring.datasource.url=jdbc:h2:mem:contract_event_handlers_test;DB_CLOSE_DELAY=-1",
            "telemetry.processing.fixed-delay-ms=86400000"
        })
@Transactional
class ContractEventHandlerTests {
    @Autowired
    private AiToolCallRepository aiToolCallRepository;

    @Autowired
    private EduhubAuditLogRepository auditLogRepository;

    @Autowired
    private NotificationDeliveryLogRepository deliveryLogRepository;

    @Autowired
    private RawEventRepository rawEventRepository;

    @Autowired
    private RawEventProcessor rawEventProcessor;

    @BeforeEach
    void clearEvents() {
        aiToolCallRepository.deleteAll();
        auditLogRepository.deleteAll();
        deliveryLogRepository.deleteAll();
        rawEventRepository.deleteAll();
    }

    @Test
    void processesAiToolCallAndUsesEnvelopeOccurredAt() {
        RawEvent event = saveEvent("ai.tool_call", "{\"toolName\":\"web_search\"}");

        rawEventProcessor.processPendingEvents();

        AiToolCall toolCall = aiToolCallRepository.findAll().getFirst();
        assertEquals("web_search", toolCall.getToolName());
        assertEquals(event.getOccurredAt(), toolCall.getOccurredAt());
        assertEquals(RawEvent.ProcessStatus.PROCESSED, loadEvent(event).getProcessStatus());
    }

    @Test
    void rejectsAiToolCallWithoutToolName() {
        RawEvent event = saveEvent("ai.tool_call", "{}");

        rawEventProcessor.processPendingEvents();

        assertEquals(0, aiToolCallRepository.count());
        assertEquals(RawEvent.ProcessStatus.FAILED, loadEvent(event).getProcessStatus());
    }

    @Test
    void processesAuditPayloadAndStoresStructuredChanges() {
        RawEvent event = saveEvent(
                "eduhub.audit",
                """
                {
                  "action": "COURSE_GRADE_CORRECTED",
                  "actorType": "USER",
                  "actorUserId": 42,
                  "actorRole": "LECTURER",
                  "entityType": "ENROLLMENT",
                  "entityId": "105",
                  "outcome": "SUCCESS",
                  "context": {"studentId": 18, "inputMethod": "UI"},
                  "changedFields": ["finalExamScore"],
                  "changes": {"finalExamScore": {"before": 7.0, "after": 7.5}}
                }
                """);

        rawEventProcessor.processPendingEvents();

        EduhubAuditLog auditLog = auditLogRepository.findAll().getFirst();
        assertEquals(event.getEventId(), auditLog.getEventId());
        assertEquals(event.getSource(), auditLog.getSource());
        assertEquals(event.getTraceId(), auditLog.getTraceId());
        assertEquals("COURSE_GRADE_CORRECTED", auditLog.getAction());
        assertEquals(EduhubAuditLog.ActorType.USER, auditLog.getActorType());
        assertEquals("42", auditLog.getActorUserId());
        assertEquals(EduhubAuditLog.Outcome.SUCCESS, auditLog.getOutcome());
        assertEquals("[\"finalExamScore\"]", auditLog.getChangedFields());
        assertEquals("{\"finalExamScore\":{\"before\":7.0,\"after\":7.5}}", auditLog.getChanges());
        assertEquals(RawEvent.ProcessStatus.PROCESSED, loadEvent(event).getProcessStatus());
    }

    @Test
    void processesNotificationDeliveryAndKeepsRetryMetadata() {
        RawEvent event = saveEvent(
                "notification.delivery",
                """
                {
                  "channel": "EMAIL",
                  "templateType": "ADMISSION_RESULT",
                  "status": "FAILED",
                  "notificationId": "notification-1",
                  "admissionId": "admission-5",
                  "studentId": 18,
                  "userId": "42",
                  "attemptNumber": 2,
                  "trigger": "SCHEDULED_RETRY",
                  "willRetry": true,
                  "nextRetryAt": "2026-12-06T10:00:00Z",
                  "errorCode": "SMTP_TEMPORARY"
                }
                """);

        rawEventProcessor.processPendingEvents();

        NotificationDeliveryLog deliveryLog = deliveryLogRepository.findAll().getFirst();
        assertEquals(event.getEventId(), deliveryLog.getEventId());
        assertEquals(NotificationDeliveryLog.Channel.EMAIL, deliveryLog.getChannel());
        assertEquals(NotificationDeliveryLog.Status.FAILED, deliveryLog.getStatus());
        assertEquals("18", deliveryLog.getStudentId());
        assertEquals(2, deliveryLog.getAttemptNumber());
        assertEquals(NotificationDeliveryLog.Trigger.SCHEDULED_RETRY, deliveryLog.getTrigger());
        assertEquals(true, deliveryLog.getWillRetry());
        assertEquals(Instant.parse("2026-12-06T10:00:00Z"), deliveryLog.getNextRetryAt());
        assertEquals(RawEvent.ProcessStatus.PROCESSED, loadEvent(event).getProcessStatus());
    }

    @Test
    void rejectsAuditPayloadMissingActorUserIdWithoutCreatingLog() {
        RawEvent event = saveEvent(
                "eduhub.audit",
                """
                {
                  "action": "COURSE_GRADE_CORRECTED",
                  "actorType": "USER",
                  "entityType": "ENROLLMENT",
                  "outcome": "SUCCESS"
                }
                """);

        rawEventProcessor.processPendingEvents();

        assertEquals(RawEvent.ProcessStatus.FAILED, loadEvent(event).getProcessStatus());
        assertEquals(0, auditLogRepository.count());
    }

    private RawEvent saveEvent(String eventType, String payload) {
        return rawEventRepository.saveAndFlush(RawEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(eventType)
                .source("eduhub-system")
                .occurredAt(Instant.parse("2026-12-06T09:00:00Z"))
                .schemaVersion(1)
                .traceId("trace-contract-test")
                .payload(payload)
                .build());
    }

    private RawEvent loadEvent(RawEvent event) {
        return rawEventRepository.findById(event.getEventId()).orElseThrow();
    }
}
