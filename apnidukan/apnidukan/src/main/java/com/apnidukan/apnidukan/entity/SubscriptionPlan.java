package com.apnidukan.apnidukan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "subscription_plans")
@Getter
@Setter
@NoArgsConstructor
public class SubscriptionPlan extends TimestampedEntity {
    @Column(name = "plan_code", nullable = false, unique = true, length = 32)
    private String planCode;
    @Column(name = "plan_name", nullable = false, length = 100)
    private String planName;
    @Column(length = 500)
    private String description;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;
    @Column(name = "billing_period", nullable = false, length = 16)
    private String billingPeriod;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "limits_config", nullable = false, columnDefinition = "json")
    private String limitsConfig;
    @Column(nullable = false)
    private boolean active;
}
