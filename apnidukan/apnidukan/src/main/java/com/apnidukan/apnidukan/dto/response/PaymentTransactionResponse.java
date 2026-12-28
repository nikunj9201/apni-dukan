package com.apnidukan.apnidukan.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentTransactionResponse(
        Long transactionId,
        String gatewayTransactionId,
        String transactionType,
        String transactionStatus,
        BigDecimal amount,
        String gatewayReference,
        String notes,
        LocalDateTime createdAt) {
}
