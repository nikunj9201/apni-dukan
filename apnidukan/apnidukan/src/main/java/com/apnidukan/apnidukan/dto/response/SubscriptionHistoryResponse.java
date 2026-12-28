package com.apnidukan.apnidukan.dto.response;

import java.time.LocalDateTime;

public record SubscriptionHistoryResponse(
        Long historyId,
        String eventType,
        String subscriptionStatus,
        String paymentStatus,
        String notes,
        LocalDateTime createdAt) {
}
