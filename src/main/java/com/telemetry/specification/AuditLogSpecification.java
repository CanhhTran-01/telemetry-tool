package com.telemetry.specification;

import com.telemetry.entity.AuditLog;
import com.telemetry.entity.AuditLog.ActorType;
import com.telemetry.entity.AuditLog.Outcome;
import com.telemetry.entity.AuditLog.Source;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

public final class AuditLogSpecification {
    private static final List<String> SEARCH_FIELDS = List.of(
            "eventId",
            "traceId",
            "actorUserId",
            "actorRole",
            "entityId",
            "entityType",
            "action",
            "reasonCode",
            "source");

    private AuditLogSpecification() {}

    public static Specification<AuditLog> search(Outcome outcome, ActorType actorType, String query) {
        return (root, criteriaQuery, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (outcome != null) predicates.add(builder.equal(root.get("outcome"), outcome));
            if (actorType != null) predicates.add(builder.equal(root.get("actorType"), actorType));
            if (query != null && !query.isBlank()) {
                String keyword = query.strip().toLowerCase(Locale.ROOT);
                String pattern = "%" + escapeLike(keyword) + "%";
                List<Predicate> matches = new ArrayList<>();
                for (String field : SEARCH_FIELDS) {
                    matches.add(builder.like(builder.lower(root.get(field)), pattern, '\\'));
                }
                for (Source source : Source.values()) {
                    if (source.getLabel().toLowerCase(Locale.ROOT).contains(keyword)) {
                        matches.add(builder.equal(
                                builder.lower(builder.trim(root.get("source"))),
                                source.name().toLowerCase(Locale.ROOT)));
                    }
                }
                predicates.add(builder.or(matches.toArray(Predicate[]::new)));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
