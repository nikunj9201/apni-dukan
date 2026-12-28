package com.apnidukan.apnidukan.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DeliveryAssignmentRequest(
        @NotBlank @Size(max = 120) String deliveryPersonName,
        @NotBlank @Pattern(regexp = "^\\+?[0-9]{7,15}$") String deliveryContactPhone,
        @Size(max = 1000) String note) {
}
