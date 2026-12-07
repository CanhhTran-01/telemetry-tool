package com.telemetry.repository;

import com.telemetry.entity.EduhubAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EduhubAuditLogRepository extends JpaRepository<EduhubAuditLog, Long> {
    boolean existsByEventId(String eventId);
}
