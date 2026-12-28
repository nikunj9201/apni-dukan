package com.apnidukan.apnidukan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "email_notification_logs")
@Getter
@Setter
@NoArgsConstructor
public class EmailNotificationLog extends CreatedEntity {
    @Column(name = "recipient_email", nullable = false, length = 254)
    private String recipientEmail;
    @Column(name = "notification_type", nullable = false, length = 60)
    private String notificationType;
    @Column(nullable = false, length = 255)
    private String subject;
    @Column(name = "delivery_status", nullable = false, length = 20)
    private String deliveryStatus;
    @Column(name = "reference_type", length = 40)
    private String referenceType;
    @Column(name = "reference_id")
    private Long referenceId;
    @Column(name = "idempotency_key", unique = true, length = 180)
    private String idempotencyKey;
    @Column(name = "error_message", length = 1000)
    private String errorMessage;
    @Column(name = "sent_at")
    private LocalDateTime sentAt;
}
