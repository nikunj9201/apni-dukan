package com.apnidukan.apnidukan.dto.request;

import com.apnidukan.apnidukan.enums.CustomerAddressType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CustomerAddressRequest(
        @NotNull CustomerAddressType addressType,
        @Size(max = 80) String houseNumber,
        @Size(max = 180) String street,
        @NotBlank @Size(max = 180) String area,
        @Size(max = 180) String landmark,
        @NotBlank @Size(max = 120) String city,
        @NotBlank @Size(max = 120) String state,
        @NotBlank @Pattern(regexp = "^[1-9][0-9]{5}$", message = "Pincode must be a valid 6-digit Indian pincode")
        String pincode,
        @DecimalMin("-90.0") @DecimalMax("90.0") BigDecimal latitude,
        @DecimalMin("-180.0") @DecimalMax("180.0") BigDecimal longitude,
        boolean isDefault) {
}
