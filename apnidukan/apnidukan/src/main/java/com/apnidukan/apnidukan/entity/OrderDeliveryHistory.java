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
@Table(name = "order_delivery_history")
@Getter
@Setter
@NoArgsConstructor
public class OrderDeliveryHistory extends CreatedEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by_user_id")
    private User changedBy;
    @Column(name = "event_type", nullable = false, length = 32)
    private String eventType;
    @Column(name = "delivery_person_name", length = 120)
    private String deliveryPersonName;
    @Column(name = "delivery_contact_phone", length = 20)
    private String deliveryContactPhone;
    @Column(length = 1000)
    private String notes;
}
