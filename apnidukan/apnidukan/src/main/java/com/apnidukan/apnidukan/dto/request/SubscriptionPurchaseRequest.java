package com.apnidukan.apnidukan.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record SubscriptionPurchaseRequest(@NotNull @Positive Long planId) {
}
