package com.apnidukan.apnidukan.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProductRequest(
        @NotBlank @Size(max = 200) String productName,
        @Size(max = 5000) String description,
        @Size(max = 120) String brand,
        @NotBlank @Size(max = 80) String sku,
        @Size(max = 80) String barcode,
        @NotNull @Positive Long categoryId,
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal mrp,
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal sellingPrice,
        @NotBlank @Size(max = 32) String unit,
        @NotBlank @Pattern(regexp = "ACTIVE|INACTIVE") String productStatus,
        @NotNull @PositiveOrZero Integer stockQuantity,
        @NotNull @PositiveOrZero Integer minimumStockLevel) {
}
