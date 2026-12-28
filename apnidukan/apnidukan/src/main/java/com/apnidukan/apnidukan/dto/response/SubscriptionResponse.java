package com.apnidukan.apnidukan.dto.response;

import java.time.LocalDateTime;

public record SubscriptionResponse(
        Long subscriptionId,
        Long shopkeeperId,
        Long planId,
        String planCode,
        String planName,
        String billingPeriod,
        String subscriptionStatus,
        String paymentStatus,
        LocalDateTime startsAt,
        LocalDateTime expiresAt,
        boolean autoRenew) {
}
