package com.apnidukan.apnidukan.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record MinimumStockLevelRequest(@NotNull @PositiveOrZero Integer minimumStockLevel) {
}
