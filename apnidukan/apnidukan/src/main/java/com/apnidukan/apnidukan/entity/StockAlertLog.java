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
@Table(name = "stock_alert_logs")
@Getter
@Setter
@NoArgsConstructor
public class StockAlertLog extends CreatedEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shop_id", nullable = false)
    private Shop shop;
    @Column(name = "alert_type", nullable = false, length = 20)
    private String alertType;
    @Column(name = "previous_stock", nullable = false)
    private int previousStock;
    @Column(name = "current_stock", nullable = false)
    private int currentStock;
    @Column(name = "event_key", unique = true, length = 160)
    private String eventKey;
    @Column(name = "email_sent", nullable = false)
    private boolean emailSent;
    @Column(name = "sent_at")
    private LocalDateTime sentAt;
}
