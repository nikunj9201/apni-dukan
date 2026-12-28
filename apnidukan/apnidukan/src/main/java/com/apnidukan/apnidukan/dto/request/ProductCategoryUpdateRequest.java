package com.apnidukan.apnidukan.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProductCategoryUpdateRequest(
        @NotBlank @Size(max = 120) String name,
        @Size(max = 500) String description) {
}
