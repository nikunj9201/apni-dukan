package com.apnidukan.apnidukan.dto.request;

import jakarta.validation.constraints.NotNull;

public record AdminCouponStatusRequest(@NotNull Boolean active) {
}
