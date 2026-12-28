package com.apnidukan.apnidukan.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CashfreeVendorMappingRequest(
        @NotBlank @Size(max = 120) String vendorId,
        @NotBlank @Pattern(regexp = "PENDING|ACTIVE|REJECTED") String status) {
}
