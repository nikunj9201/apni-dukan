package com.apnidukan.apnidukan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "shop_categories")
@Getter
@Setter
@NoArgsConstructor
public class ShopCategory extends TimestampedEntity {
    @Column(nullable = false, unique = true, length = 100)
    private String name;
    @Column(length = 500)
    private String description;
    @Column(nullable = false)
    private boolean active;
}
