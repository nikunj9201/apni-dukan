package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.entity.EmailNotificationLog;
import com.apnidukan.apnidukan.entity.StockAlertLog;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.repository.EmailNotificationLogRepository;
import com.apnidukan.apnidukan.repository.StockAlertLogRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Service
public class StockAlertDeliveryService {
    private final EmailNotificationLogRepository emailLogRepository;
    private final StockAlertLogRepository stockAlertRepository;

    public StockAlertDeliveryService(EmailNotificationLogRepository emailLogRepository,
                                     StockAlertLogRepository stockAlertRepository) {
        this.emailLogRepository = emailLogRepository;
        this.stockAlertRepository = stockAlertRepository;
    }

    @Transactional
    public void recordDelivery(Long alertId, Long notificationId, boolean delivered) {
        EmailNotificationLog notification = emailLogRepository.findByIdForUpdate(notificationId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOTIFICATION_NOT_FOUND",
                        "Email notification log not found"));
        StockAlertLog alert = stockAlertRepository.findById(alertId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STOCK_ALERT_NOT_FOUND",
                        "Stock alert log not found"));
        if (delivered) {
            LocalDateTime sentAt = LocalDateTime.now(ZoneOffset.UTC);
            notification.setDeliveryStatus("SENT");
            notification.setSentAt(sentAt);
            notification.setErrorMessage(null);
            alert.setEmailSent(true);
            alert.setSentAt(sentAt);
        } else {
            notification.setDeliveryStatus("FAILED");
            notification.setErrorMessage("Email service reported delivery failure");
        }
    }
}
