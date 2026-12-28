package com.apnidukan.apnidukan.dto.request;

import jakarta.validation.constraints.NotNull;

public record ProductCategoryStatusRequest(@NotNull Boolean active) {
}
