package com.apnidukan.apnidukan.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record StockQuantityRequest(
        @NotNull @Positive Integer quantity,
        @NotBlank @Size(max = 500) String reason) {
}
