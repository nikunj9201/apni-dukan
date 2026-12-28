package com.apnidukan.apnidukan.notification;

public record EmailDeliveryEvent(String recipient, String subject, String templateName, String displayName,
                                 String messageValue, String notificationType) {
}
