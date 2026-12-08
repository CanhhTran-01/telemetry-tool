package com.telemetry.service;

import com.telemetry.dto.AuditLogDetailResponse;
import com.telemetry.dto.AuditLogResponse;
import com.telemetry.dto.AuditStatsResponse;
import com.telemetry.dto.PageResponse;
import com.telemetry.entity.AuditLog;
import com.telemetry.entity.AuditLog.ActorType;
import com.telemetry.entity.AuditLog.Outcome;
import com.telemetry.exception.AppException;
import com.telemetry.exception.ErrorCode;
import com.telemetry.repository.AuditLogRepository;
import com.telemetry.specification.AuditLogSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class AuditLogService {
    private final AuditLogRepository repository;
    private final ObjectMapper objectMapper;

    @Transactional
    public void recordIfAbsent(AuditLog log) {
        if (!repository.existsByEventId(log.getEventId())) repository.save(log);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> search(
            Outcome outcome, ActorType actorType, String query, int page, int size) {
        Page<AuditLog> logs = repository.findAll(
                AuditLogSpecification.search(outcome, actorType, query),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "occurredAt", "id")));
        return PageResponse.from(logs.map(AuditLogResponse::from));
    }

    @Transactional(readOnly = true)
    public AuditStatsResponse stats() {
        return repository.summarize();
    }

    @Transactional(readOnly = true)
    public AuditLogDetailResponse get(String eventId) {
        AuditLog log =
                repository.findByEventId(eventId).orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        return new AuditLogDetailResponse(
                AuditLogResponse.from(log),
                readJson(log.getChangedFields()),
                readJson(log.getChanges()),
                readJson(log.getContext()));
    }

    private JsonNode readJson(String value) {
        return value == null ? null : objectMapper.readTree(value);
    }
}
