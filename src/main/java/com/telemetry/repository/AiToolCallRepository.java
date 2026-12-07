package com.telemetry.repository;

import com.telemetry.entity.AiToolCall;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AiToolCallRepository extends JpaRepository<AiToolCall, Long> {
    @Query(
            """
            select count(call)
            from AiToolCall call
            where (:from is null or call.occurredAt >= :from)
              and (:to is null or call.occurredAt <= :to)
            """)
    Long countCalls(@Param("from") Instant from, @Param("to") Instant to);

    @Query(
            """
            select call.toolName as toolName, count(call) as callCount
            from AiToolCall call
            where (:from is null or call.occurredAt >= :from)
              and (:to is null or call.occurredAt <= :to)
            group by call.toolName
            order by count(call) desc, call.toolName
            """)
    List<AiToolCallGroupProjection> countByToolName(@Param("from") Instant from, @Param("to") Instant to);

    interface AiToolCallGroupProjection {
        String getToolName();

        Long getCallCount();
    }
}
