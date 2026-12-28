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
@Table(name = "subscriptions")
@Getter
@Setter
@NoArgsConstructor
public class Subscription extends TimestampedEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shopkeeper_id", nullable = false)
    private Shopkeeper shopkeeper;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plan_id", nullable = false)
    private SubscriptionPlan plan;
    @Column(name = "subscription_status", nullable = false, length = 20)
    private String subscriptionStatus;
    @Column(name = "payment_status", nullable = false, length = 24)
    private String paymentStatus;
    @Column(name = "starts_at")
    private LocalDateTime startsAt;
    @Column(name = "expires_at")
    private LocalDateTime expiresAt;
    @Column(name = "auto_renew", nullable = false)
    private boolean autoRenew;
}
