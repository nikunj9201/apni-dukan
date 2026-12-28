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
import java.time.LocalDate;

@Entity
@Table(name = "products")
@Getter
@Setter
@NoArgsConstructor
public class Product extends TimestampedEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shop_id", nullable = false)
    private Shop shop;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private ProductCategory category;
    @Column(name = "product_name", nullable = false, length = 200)
    private String productName;
    @Column(columnDefinition = "text")
    private String description;
    @Column(length = 120)
    private String brand;
    @Column(nullable = false, length = 80)
    private String sku;
    @Column(length = 80)
    private String barcode;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal mrp;
    @Column(name = "selling_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal sellingPrice;
    @Column(name = "stock_quantity", nullable = false)
    private int stockQuantity;
    @Column(name = "minimum_stock_level", nullable = false)
    private int minimumStockLevel;
    @Column(nullable = false, length = 32)
    private String unit;
    @Column(name = "product_status", nullable = false, length = 20)
    private String productStatus;
    @Column(name = "expiry_date")
    private LocalDate expiryDate;
}
