package com.apnidukan.apnidukan.dto.response;

import java.math.BigDecimal;

public record PaymentSessionResponse(
        Long paymentId,
        Long orderId,
        String gateway,
        String gatewayOrderId,
        String paymentSessionId,
        String paymentStatus,
        BigDecimal amount,
        String currency) {
}
