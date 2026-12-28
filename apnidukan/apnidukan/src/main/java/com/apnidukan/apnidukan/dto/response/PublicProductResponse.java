package com.apnidukan.apnidukan.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record PublicProductResponse(
        Long productId,
        String productName,
        String description,
        String brand,
        Long categoryId,
        String category,
        BigDecimal mrp,
        BigDecimal sellingPrice,
        String unit,
        List<ProductImageResponse> images) {
}
