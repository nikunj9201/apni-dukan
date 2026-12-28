package com.apnidukan.apnidukan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "orders")
@Getter
@Setter
@NoArgsConstructor
public class Order extends TimestampedEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private CustomerProfile customer;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shop_id", nullable = false)
    private Shop shop;
    @Column(name = "order_number", nullable = false, unique = true, length = 40)
    private String orderNumber;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;
    @Column(name = "delivery_charge", nullable = false, precision = 12, scale = 2)
    private BigDecimal deliveryCharge;
    @Column(name = "discount_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal discountAmount;
    @Column(name = "platform_commission", nullable = false, precision = 12, scale = 2)
    private BigDecimal platformCommission;
    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;
    @Column(name = "payment_method", nullable = false, length = 24)
    private String paymentMethod;
    @Column(name = "payment_status", nullable = false, length = 24)
    private String paymentStatus;
    @Column(name = "order_status", nullable = false, length = 32)
    private String orderStatus;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "delivery_address_snapshot", nullable = false, columnDefinition = "json")
    private String deliveryAddressSnapshot;
    @Column(name = "customer_notes", length = 1000)
    private String customerNotes;
    @Column(name = "delivery_person_name", length = 120)
    private String deliveryPersonName;
    @Column(name = "delivery_contact_phone", length = 20)
    private String deliveryContactPhone;
    @Column(name = "delivery_assigned_at")
    private LocalDateTime deliveryAssignedAt;
    @Column(name = "estimated_delivery_at")
    private LocalDateTime estimatedDeliveryAt;
    @Column(name = "out_for_delivery_at")
    private LocalDateTime outForDeliveryAt;
    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;
    @Column(name = "delivery_notes", length = 1000)
    private String deliveryNotes;
}
