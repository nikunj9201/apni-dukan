package com.apnidukan.apnidukan.dto.request;

import jakarta.validation.constraints.NotNull;

public record SubscriptionPlanStatusRequest(@NotNull Boolean active) {
}
