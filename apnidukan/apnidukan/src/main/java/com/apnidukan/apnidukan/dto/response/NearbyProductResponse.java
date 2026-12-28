package com.apnidukan.apnidukan.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record NearbyProductResponse(
        Long productId,
        String productName,
        String description,
        String brand,
        String category,
        BigDecimal mrp,
        BigDecimal sellingPrice,
        String unit,
        List<ProductImageResponse> images,
        Long shopId,
        String shopName,
        String shopStatus,
        BigDecimal distanceKm,
        BigDecimal deliveryRadiusKm,
        boolean deliverable) {
}
