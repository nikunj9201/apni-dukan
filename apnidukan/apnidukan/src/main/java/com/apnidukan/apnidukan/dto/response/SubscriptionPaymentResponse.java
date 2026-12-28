package com.apnidukan.apnidukan.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record SubscriptionPaymentResponse(
        Long subscriptionId,
        String subscriptionStatus,
        String paymentStatus,
        String gateway,
        String gatewayOrderId,
        String paymentSessionId,
        BigDecimal amount,
        String currency,
        LocalDateTime startsAt,
        LocalDateTime expiresAt,
        String message) {
}
