package com.apnidukan.apnidukan.dto.response;

import java.time.LocalDateTime;
import java.util.List;

public record OrderTrackingResponse(
        Long orderId,
        String orderNumber,
        String shopName,
        String orderStatus,
        LocalDateTime estimatedDeliveryAt,
        LocalDateTime outForDeliveryAt,
        LocalDateTime deliveredAt,
        String deliveryPersonName,
        String deliveryContactPhone,
        String deliveryNotes,
        List<OrderStatusHistoryResponse> statusHistory,
        List<OrderDeliveryHistoryResponse> deliveryHistory) {
}
