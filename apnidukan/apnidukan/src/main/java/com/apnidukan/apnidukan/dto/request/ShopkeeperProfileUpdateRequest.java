package com.apnidukan.apnidukan.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ShopkeeperProfileUpdateRequest(
        @Size(max = 180) String businessName,
        @Size(max = 150) String fullName,
        @Pattern(regexp = "^\\+?[0-9]{10,15}$") String mobileNumber) {
}
