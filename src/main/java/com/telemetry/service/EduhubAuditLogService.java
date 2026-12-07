package com.telemetry.service;

import com.telemetry.entity.EduhubAuditLog;
import com.telemetry.repository.EduhubAuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EduhubAuditLogService {
    private final EduhubAuditLogRepository repository;

    @Transactional
    public void recordIfAbsent(EduhubAuditLog log) {
        if (!repository.existsByEventId(log.getEventId())) repository.save(log);
    }
}
