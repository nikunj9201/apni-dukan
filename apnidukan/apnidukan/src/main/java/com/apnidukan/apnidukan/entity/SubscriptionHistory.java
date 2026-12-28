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

@Entity
@Table(name = "subscription_history")
@Getter
@Setter
@NoArgsConstructor
public class SubscriptionHistory extends CreatedEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subscription_id", nullable = false)
    private Subscription subscription;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by_user_id")
    private User changedBy;
    @Column(name = "event_type", nullable = false, length = 32)
    private String eventType;
    @Column(name = "subscription_status", nullable = false, length = 20)
    private String subscriptionStatus;
    @Column(name = "payment_status", nullable = false, length = 24)
    private String paymentStatus;
    @Column(length = 500)
    private String notes;
}
