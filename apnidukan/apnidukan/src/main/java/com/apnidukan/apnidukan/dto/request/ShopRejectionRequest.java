package com.apnidukan.apnidukan.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ShopRejectionRequest(@NotBlank @Size(max = 1000) String reason) {
}
