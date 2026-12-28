package com.apnidukan.apnidukan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "coupons")
@Getter
@Setter
@NoArgsConstructor
public class Coupon extends TimestampedEntity {
    @Column(nullable = false, unique = true, length = 40)
    private String code;
    @Column(length = 500)
    private String description;
    @Column(name = "discount_type", nullable = false, length = 16)
    private String discountType;
    @Column(name = "discount_value", nullable = false, precision = 12, scale = 2)
    private BigDecimal discountValue;
    @Column(name = "maximum_discount", precision = 12, scale = 2)
    private BigDecimal maximumDiscount;
    @Column(name = "minimum_order_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal minimumOrderAmount;
    @Column(name = "starts_at")
    private LocalDateTime startsAt;
    @Column(name = "expires_at")
    private LocalDateTime expiresAt;
    @Column(name = "usage_limit")
    private Integer usageLimit;
    @Column(name = "usage_count", nullable = false)
    private int usageCount;
    @Column(nullable = false)
    private boolean active;
}
