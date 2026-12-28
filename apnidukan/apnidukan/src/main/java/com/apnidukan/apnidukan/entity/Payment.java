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
@Table(name = "payments")
@Getter
@Setter
@NoArgsConstructor
public class Payment extends TimestampedEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;
    @Column(nullable = false, length = 32)
    private String gateway;
    @Column(name = "gateway_order_id", length = 160)
    private String gatewayOrderId;
    @Column(name = "payment_session_id", length = 512)
    private String paymentSessionId;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;
    @Column(name = "gateway_charge_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal gatewayChargeAmount;
    @Column(name = "refund_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal refundAmount;
    @Column(name = "shopkeeper_payable_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal shopkeeperPayableAmount;
    @Column(nullable = false, columnDefinition = "CHAR(3)")
    private String currency;
    @Column(name = "payment_status", nullable = false, length = 24)
    private String paymentStatus;
    @Column(name = "idempotency_key", unique = true, length = 160)
    private String idempotencyKey;
}
