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
@Table(name = "product_images")
@Getter
@Setter
@NoArgsConstructor
public class ProductImage extends CreatedEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    @Column(name = "image_key", nullable = false, length = 512)
    private String imageKey;
    @Column(name = "image_url", length = 1024)
    private String imageUrl;
    @Column(name = "thumbnail_key", length = 512)
    private String thumbnailKey;
    @Column(name = "medium_key", length = 512)
    private String mediumKey;
    @Column(name = "content_type", length = 100)
    private String contentType;
    @Column(name = "file_size")
    private Long fileSize;
    @Column
    private Integer width;
    @Column
    private Integer height;
    @Column(name = "display_order", nullable = false, columnDefinition = "SMALLINT UNSIGNED")
    private int displayOrder;
    @Column(name = "is_primary", nullable = false)
    private boolean primary;
}
