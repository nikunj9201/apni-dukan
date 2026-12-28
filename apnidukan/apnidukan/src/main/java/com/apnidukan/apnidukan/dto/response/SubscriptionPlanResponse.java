package com.apnidukan.apnidukan.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record SubscriptionPlanResponse(
        Long planId,
        String planCode,
        String planName,
        String description,
        BigDecimal price,
        String billingPeriod,
        String limitsConfig,
        boolean active,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
