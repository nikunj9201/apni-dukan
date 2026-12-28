package com.apnidukan.apnidukan.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AdminCouponRequest(
        @NotBlank @Size(max = 40) String code,
        @Size(max = 500) String description,
        @NotBlank String discountType,
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal discountValue,
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal maximumDiscount,
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal minimumOrderAmount,
        LocalDateTime startsAt,
        LocalDateTime expiresAt,
        @Positive Integer usageLimit) {
}
