package com.apnidukan.apnidukan.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record SubscriptionPlanRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9_-]{2,32}$") String planCode,
        @NotBlank @Size(max = 100) String planName,
        @Size(max = 500) String description,
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal price,
        @NotNull @Pattern(regexp = "MONTHLY|YEARLY") String billingPeriod,
        String limitsConfig) {
}
