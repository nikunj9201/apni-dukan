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
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "shops")
@Getter
@Setter
@NoArgsConstructor
public class Shop extends TimestampedEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shopkeeper_id", nullable = false)
    private Shopkeeper shopkeeper;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shop_category_id", nullable = false)
    private ShopCategory category;
    @Column(name = "shop_name", nullable = false, length = 180)
    private String shopName;
    @Column(columnDefinition = "text")
    private String description;
    @Column(name = "contact_number", nullable = false, length = 20)
    private String contactNumber;
    @Column(length = 254)
    private String email;
    @Column(nullable = false)
    private String address;
    @Column(nullable = false, length = 180)
    private String area;
    @Column(length = 180)
    private String landmark;
    @Column(nullable = false, length = 120)
    private String city;
    @Column(nullable = false, length = 120)
    private String state;
    @Column(nullable = false, length = 10)
    private String pincode;
    @Column(nullable = false, precision = 10, scale = 7)
    private BigDecimal latitude;
    @Column(nullable = false, precision = 10, scale = 7)
    private BigDecimal longitude;
    @Column(name = "delivery_radius_km", nullable = false, precision = 6, scale = 2)
    private BigDecimal deliveryRadiusKm;
    @Column(name = "minimum_order_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal minimumOrderAmount;
    @Column(name = "estimated_delivery_minutes", nullable = false, columnDefinition = "SMALLINT UNSIGNED")
    private int estimatedDeliveryMinutes;
    @Column(name = "opening_time")
    private LocalTime openingTime;
    @Column(name = "closing_time")
    private LocalTime closingTime;
    @Column(name = "shop_status", nullable = false, length = 16)
    private String shopStatus;
    @Column(name = "approval_status", nullable = false, length = 16)
    private String approvalStatus;
    @Column(name = "rejection_reason", length = 1000)
    private String rejectionReason;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by_user_id")
    private User reviewedBy;
    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;
    @Column(name = "logo_image_key", length = 512)
    private String logoImageKey;
    @Column(name = "logo_thumbnail_key", length = 512)
    private String logoThumbnailKey;
    @Column(name = "logo_medium_key", length = 512)
    private String logoMediumKey;
    @Column(name = "logo_content_type", length = 100)
    private String logoContentType;
    @Column(name = "logo_file_size")
    private Long logoFileSize;
    @Column(name = "logo_width")
    private Integer logoWidth;
    @Column(name = "logo_height")
    private Integer logoHeight;
    @Column(name = "cover_image_key", length = 512)
    private String coverImageKey;
    @Column(name = "cover_thumbnail_key", length = 512)
    private String coverThumbnailKey;
    @Column(name = "cover_medium_key", length = 512)
    private String coverMediumKey;
    @Column(name = "cover_content_type", length = 100)
    private String coverContentType;
    @Column(name = "cover_file_size")
    private Long coverFileSize;
    @Column(name = "cover_width")
    private Integer coverWidth;
    @Column(name = "cover_height")
    private Integer coverHeight;
}
