package com.apnidukan.apnidukan.dto.response;

import java.time.LocalDateTime;

public record OrderStatusHistoryResponse(
        Long historyId,
        String previousStatus,
        String newStatus,
        String notes,
        LocalDateTime createdAt) {
}
