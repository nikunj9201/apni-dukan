package com.apnidukan.apnidukan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "subscription_webhook_events")
@Getter
@Setter
@NoArgsConstructor
public class SubscriptionWebhookEvent extends CreatedEntity {
    @Column(name = "gateway_event_id", nullable = false, unique = true, length = 180)
    private String gatewayEventId;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subscription_payment_id")
    private SubscriptionPayment subscriptionPayment;
    @Column(name = "event_type", nullable = false, length = 80)
    private String eventType;
    @Column(name = "processing_status", nullable = false, length = 24)
    private String processingStatus;
    @Column(name = "processed_at")
    private LocalDateTime processedAt;
}
