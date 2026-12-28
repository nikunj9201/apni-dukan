package com.apnidukan.apnidukan.notification;

public record SubscriptionEmailEvent(Long emailNotificationId, String recipient, String subject,
                                     String displayName, String messageValue, String notificationType) {
}
