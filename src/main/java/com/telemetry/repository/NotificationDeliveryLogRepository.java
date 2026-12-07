package com.telemetry.repository;

import com.telemetry.entity.NotificationDeliveryLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationDeliveryLogRepository extends JpaRepository<NotificationDeliveryLog, Long> {
    boolean existsByEventId(String eventId);
}
