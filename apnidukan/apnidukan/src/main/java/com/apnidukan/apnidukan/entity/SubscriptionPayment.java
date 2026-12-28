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

import java.math.BigDecimal;

@Entity
@Table(name = "subscription_payments")
@Getter
@Setter
@NoArgsConstructor
public class SubscriptionPayment extends TimestampedEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subscription_id", nullable = false)
    private Subscription subscription;
    @Column(nullable = false, length = 32)
    private String gateway;
    @Column(name = "gateway_order_id", unique = true, length = 160)
    private String gatewayOrderId;
    @Column(name = "payment_session_id", length = 512)
    private String paymentSessionId;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;
    @Column(nullable = false, length = 3)
    private String currency;
    @Column(name = "payment_status", nullable = false, length = 24)
    private String paymentStatus;
    @Column(name = "gateway_transaction_id", unique = true, length = 160)
    private String gatewayTransactionId;
    @Column(name = "idempotency_key", nullable = false, unique = true, length = 180)
    private String idempotencyKey;
}
