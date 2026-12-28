package com.apnidukan.apnidukan.payment;

import java.math.BigDecimal;

public record GatewayOrderRequest(
        String orderId,
        BigDecimal amount,
        String currency,
        String customerId,
        String customerName,
        String customerEmail,
        String customerPhone,
        String vendorId,
        BigDecimal vendorAmount,
        String idempotencyKey) {
}
