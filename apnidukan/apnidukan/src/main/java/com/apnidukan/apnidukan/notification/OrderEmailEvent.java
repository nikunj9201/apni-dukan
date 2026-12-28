package com.apnidukan.apnidukan.notification;

public record OrderEmailEvent(
        Long emailNotificationId,
        String recipient,
        String subject,
        String displayName,
        String messageValue,
        String notificationType) {
}
