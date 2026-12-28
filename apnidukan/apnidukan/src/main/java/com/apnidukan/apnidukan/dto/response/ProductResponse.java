package com.apnidukan.apnidukan.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record ProductResponse(
        Long productId,
        Long shopId,
        String productName,
        String description,
        String brand,
        String sku,
        String barcode,
        Long categoryId,
        String category,
        BigDecimal mrp,
        BigDecimal sellingPrice,
        String unit,
        String productStatus,
        int stockQuantity,
        int minimumStockLevel,
        List<ProductImageResponse> images) {
}
