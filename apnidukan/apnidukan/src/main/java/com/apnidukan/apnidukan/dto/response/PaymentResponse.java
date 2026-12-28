package com.apnidukan.apnidukan.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record PaymentResponse(
        Long paymentId,
        Long orderId,
        String orderNumber,
        String gateway,
        String gatewayOrderId,
        String paymentStatus,
        BigDecimal amount,
        BigDecimal gatewayChargeAmount,
        BigDecimal refundAmount,
        BigDecimal platformCommission,
        BigDecimal shopkeeperPayableAmount,
        String settlementStatus,
        String currency,
        List<PaymentTransactionResponse> transactions) {
}
