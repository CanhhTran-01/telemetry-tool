package com.telemetry.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.telemetry.entity.AiToolCall;
import com.telemetry.entity.AuditLog;
import com.telemetry.entity.RawEvent;
import com.telemetry.processing.RawEventProcessor;
import com.telemetry.repository.AiToolCallRepository;
import com.telemetry.repository.AuditLogRepository;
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
    private AuditLogRepository auditLogRepository;

    @Autowired
    private RawEventRepository rawEventRepository;

    @Autowired
    private RawEventProcessor rawEventProcessor;

    @BeforeEach
    void clearEvents() {
        aiToolCallRepository.deleteAll();
        auditLogRepository.deleteAll();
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

        AuditLog auditLog = auditLogRepository.findAll().getFirst();
        assertEquals(event.getEventId(), auditLog.getEventId());
        assertEquals(event.getSource(), auditLog.getSource());
        assertEquals(event.getTraceId(), auditLog.getTraceId());
        assertEquals("COURSE_GRADE_CORRECTED", auditLog.getAction());
        assertEquals(AuditLog.ActorType.USER, auditLog.getActorType());
        assertEquals("42", auditLog.getActorUserId());
        assertEquals(AuditLog.Outcome.SUCCESS, auditLog.getOutcome());
        assertEquals("[\"finalExamScore\"]", auditLog.getChangedFields());
        assertEquals("{\"finalExamScore\":{\"before\":7.0,\"after\":7.5}}", auditLog.getChanges());
        assertEquals(RawEvent.ProcessStatus.PROCESSED, loadEvent(event).getProcessStatus());
    }

    @Test
    void skipsPreviouslyStoredNotificationDelivery() {
        RawEvent event = saveEvent("notification.delivery", "{}");

        rawEventProcessor.processPendingEvents();

        assertEquals(RawEvent.ProcessStatus.SKIPPED, loadEvent(event).getProcessStatus());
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
