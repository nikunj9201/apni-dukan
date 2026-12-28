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
@Table(name = "inventory_transactions")
@Getter
@Setter
@NoArgsConstructor
public class InventoryTransaction extends CreatedEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    @Column(name = "transaction_type", nullable = false, length = 20)
    private String transactionType;
    @Column(nullable = false)
    private int quantity;
    @Column(name = "previous_stock", nullable = false)
    private int previousStock;
    @Column(name = "new_stock", nullable = false)
    private int newStock;
    @Column(name = "reference_type", length = 40)
    private String referenceType;
    @Column(name = "reference_id")
    private Long referenceId;
    @Column(length = 500)
    private String remarks;
}
