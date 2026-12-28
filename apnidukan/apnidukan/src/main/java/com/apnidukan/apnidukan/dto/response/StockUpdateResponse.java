package com.apnidukan.apnidukan.dto.response;

public record StockUpdateResponse(
        Long productId,
        int stockQuantity,
        int minimumStockLevel,
        String productStatus) {
}
