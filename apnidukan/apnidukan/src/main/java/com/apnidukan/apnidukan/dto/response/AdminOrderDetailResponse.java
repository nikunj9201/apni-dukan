package com.apnidukan.apnidukan.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record AdminOrderDetailResponse(
        Long orderId,
        String orderNumber,
        Long shopId,
        String shopName,
        Long customerId,
        String customerName,
        String customerEmail,
        String orderStatus,
        String paymentMethod,
        String paymentStatus,
        BigDecimal subtotal,
        BigDecimal discountAmount,
        BigDecimal deliveryCharge,
        BigDecimal totalAmount,
        List<OrderItemResponse> items,
        LocalDateTime createdAt) {
}
