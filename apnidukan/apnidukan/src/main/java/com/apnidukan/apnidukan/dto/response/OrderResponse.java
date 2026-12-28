package com.apnidukan.apnidukan.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(
        Long orderId,
        String orderNumber,
        Long shopId,
        String shopName,
        String orderStatus,
        String paymentMethod,
        String paymentStatus,
        BigDecimal subtotal,
        BigDecimal discountAmount,
        BigDecimal deliveryCharge,
        BigDecimal totalAmount,
        String deliveryAddressSnapshot,
        String customerNotes,
        List<OrderItemResponse> items,
        LocalDateTime createdAt,
        String deliveryPersonName,
        String deliveryContactPhone,
        LocalDateTime deliveryAssignedAt,
        LocalDateTime estimatedDeliveryAt,
        LocalDateTime outForDeliveryAt,
        LocalDateTime deliveredAt,
        String deliveryNotes) {
}
