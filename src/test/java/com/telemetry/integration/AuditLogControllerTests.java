package com.telemetry.integration;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.telemetry.entity.AuditLog;
import com.telemetry.entity.AuditLog.ActorType;
import com.telemetry.entity.AuditLog.Outcome;
import com.telemetry.repository.AuditLogRepository;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(
        properties = {
            "spring.datasource.url=jdbc:h2:mem:audit_log_api_test;DB_CLOSE_DELAY=-1",
            "telemetry.processing.fixed-delay-ms=86400000"
        })
@AutoConfigureMockMvc
@Transactional
class AuditLogControllerTests {
    private static final String ENDPOINT = "/api/audit-logs";
    private static final Instant OCCURRED_AT = Instant.parse("2026-12-08T09:42:11Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuditLogRepository repository;

    @Test
    void summarizesAllAuditOutcomesAndReturnsZerosForAnEmptyTable() throws Exception {
        mockMvc.perform(get(ENDPOINT + "/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0))
                .andExpect(jsonPath("$.data.success").value(0))
                .andExpect(jsonPath("$.data.failedOrDenied").value(0));

        for (Outcome outcome : Outcome.values()) {
            repository.save(log("audit-" + outcome, ActorType.USER, outcome).build());
        }

        mockMvc.perform(get(ENDPOINT + "/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(5))
                .andExpect(jsonPath("$.data.success").value(1))
                .andExpect(jsonPath("$.data.failedOrDenied").value(2));
    }

    @Test
    void searchesAndFiltersWithStablePagingAndLiteralWildcards() throws Exception {
        repository.save(log("audit-older", ActorType.USER, Outcome.DENIED)
                .entityId("HS_2026%")
                .occurredAt(OCCURRED_AT.minusSeconds(1))
                .build());
        repository.save(log("audit-first", ActorType.USER, Outcome.DENIED).build());
        repository.save(log("audit-second", ActorType.USER, Outcome.DENIED).build());
        repository.save(log("audit-system", ActorType.SYSTEM, Outcome.DENIED).build());
        repository.save(log("audit-success", ActorType.USER, Outcome.SUCCESS).build());
        repository.save(log("audit-wildcard", ActorType.USER, Outcome.DENIED)
                .entityId("HSX2026A")
                .source("eduhub-admission")
                .build());

        mockMvc.perform(get(ENDPOINT)
                        .param("q", " hs_2026% ")
                        .param("outcome", "DENIED")
                        .param("actorType", "USER")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].eventId").value("audit-second"))
                .andExpect(jsonPath("$.data.items[0].source").value("eduhub"))
                .andExpect(jsonPath("$.data.items[0].sourceLabel").value("Eduhub-system"))
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.totalPages").value(3));

        mockMvc.perform(get(ENDPOINT)
                        .param("q", " hs_2026% ")
                        .param("outcome", "DENIED")
                        .param("actorType", "USER")
                        .param("page", "1")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].eventId").value("audit-first"));

        mockMvc.perform(get(ENDPOINT).param("q", "TRACE-AUDIT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(6));

        mockMvc.perform(get(ENDPOINT).param("q", "EDUHUB-SYSTEM"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(5));

        mockMvc.perform(get(ENDPOINT).param("q", "eduhub-admission"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.items[0].sourceLabel").value("eduhub-admission"));
    }

    @Test
    void returnsStructuredDetailByEventId() throws Exception {
        repository.save(log("audit-detail", ActorType.USER, Outcome.SUCCESS)
                .source("EDUHUB-SYSTEM")
                .changedFields("[\"status\"]")
                .changes("{\"status\":{\"before\":null,\"after\":\"APPROVED\"}}")
                .context("{\"admissionId\":105}")
                .build());

        mockMvc.perform(get(ENDPOINT + "/{eventId}", "audit-detail"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.log.eventId").value("audit-detail"))
                .andExpect(jsonPath("$.data.log.source").value("EDUHUB-SYSTEM"))
                .andExpect(jsonPath("$.data.log.sourceLabel").value("Eduhub-system"))
                .andExpect(jsonPath("$.data.changedFields[0]").value("status"))
                .andExpect(jsonPath("$.data.changes.status.before").value(nullValue()))
                .andExpect(jsonPath("$.data.changes.status.after").value("APPROVED"))
                .andExpect(jsonPath("$.data.context.admissionId").value(105));
    }

    @Test
    void rejectsInvalidFiltersAndReportsMissingRecords() throws Exception {
        mockMvc.perform(get(ENDPOINT).param("size", "201")).andExpect(status().isBadRequest());
        mockMvc.perform(get(ENDPOINT).param("outcome", "INVALID")).andExpect(status().isBadRequest());
        mockMvc.perform(get(ENDPOINT + "/{eventId}", "missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("E005"));
    }

    private AuditLog.AuditLogBuilder log(String eventId, ActorType actorType, Outcome outcome) {
        return AuditLog.builder()
                .eventId(eventId)
                .source("eduhub")
                .traceId("trace-audit")
                .action("admission.status.update")
                .actorType(actorType)
                .actorUserId(actorType == ActorType.USER ? "CT070101" : null)
                .entityType("Admission")
                .entityId("HS_2026%")
                .outcome(outcome)
                .occurredAt(OCCURRED_AT);
    }
}
