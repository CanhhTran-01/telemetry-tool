package com.telemetry.service;

import com.telemetry.entity.NotificationDeliveryLog;
import com.telemetry.repository.NotificationDeliveryLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationDeliveryLogService {
    private final NotificationDeliveryLogRepository repository;

    @Transactional
    public void recordIfAbsent(NotificationDeliveryLog log) {
        if (!repository.existsByEventId(log.getEventId())) repository.save(log);
    }
}
