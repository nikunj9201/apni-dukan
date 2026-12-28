package com.apnidukan.apnidukan.notification;

public record StockAlertEmailEvent(
        Long stockAlertId,
        Long emailNotificationId,
        String recipient,
        String subject,
        String templateName,
        String displayName,
        String messageValue,
        String notificationType) {
}
