package com.apnidukan.apnidukan.dto.response;

import java.time.LocalDateTime;

public record InventoryTransactionResponse(
        Long transactionId,
        Long productId,
        String transactionType,
        int quantity,
        int previousStock,
        int newStock,
        String reason,
        LocalDateTime createdAt) {
}
