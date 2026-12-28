package com.apnidukan.apnidukan.dto.response;

import java.time.LocalDateTime;

public record OrderDeliveryHistoryResponse(
        Long historyId,
        String eventType,
        String deliveryPersonName,
        String deliveryContactPhone,
        String notes,
        LocalDateTime createdAt) {
}
