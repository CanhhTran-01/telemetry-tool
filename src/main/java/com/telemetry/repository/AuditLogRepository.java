package com.telemetry.repository;

import com.telemetry.dto.AuditStatsResponse;
import com.telemetry.entity.AuditLog;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long>, JpaSpecificationExecutor<AuditLog> {
    boolean existsByEventId(String eventId);

    Optional<AuditLog> findByEventId(String eventId);

    @Query(
            """
            select new com.telemetry.dto.AuditStatsResponse(
                count(a),
                count(case when a.outcome = com.telemetry.entity.AuditLog.Outcome.SUCCESS then 1 else null end),
                count(case when a.outcome in (com.telemetry.entity.AuditLog.Outcome.FAILED,
                                              com.telemetry.entity.AuditLog.Outcome.DENIED) then 1 else null end))
            from AuditLog a
            """)
    AuditStatsResponse summarize();
}
