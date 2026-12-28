package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.entity.EmailNotificationLog;
import com.apnidukan.apnidukan.repository.EmailNotificationLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class OrderEmailLogService {
    private final EmailNotificationLogRepository repository;

    public OrderEmailLogService(EmailNotificationLogRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void recordDelivery(Long notificationId, boolean delivered) {
        EmailNotificationLog log = repository.findByIdForUpdate(notificationId)
                .orElseThrow(() -> new IllegalStateException("Order email notification log not found"));
        log.setDeliveryStatus(delivered ? "SENT" : "FAILED");
        log.setSentAt(delivered ? LocalDateTime.now() : null);
        log.setErrorMessage(delivered ? null : "Email delivery failed");
    }
}
