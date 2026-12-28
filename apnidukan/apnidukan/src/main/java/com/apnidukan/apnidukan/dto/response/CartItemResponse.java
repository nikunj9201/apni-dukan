package com.apnidukan.apnidukan.dto.response;

import java.math.BigDecimal;

public record CartItemResponse(
        Long cartItemId,
        Long productId,
        String productName,
        String productStatus,
        int quantity,
        int availableStock,
        BigDecimal unitPrice,
        BigDecimal totalPrice) {
}
