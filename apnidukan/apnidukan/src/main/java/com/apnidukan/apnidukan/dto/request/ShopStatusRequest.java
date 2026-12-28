package com.apnidukan.apnidukan.dto.request;

import com.apnidukan.apnidukan.enums.ShopStatus;
import jakarta.validation.constraints.NotNull;

public record ShopStatusRequest(@NotNull ShopStatus status) {
}
