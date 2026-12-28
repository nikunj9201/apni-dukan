package com.apnidukan.apnidukan.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.AssertTrue;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;

public record ShopRegistrationRequest(
        @NotBlank @Size(max = 180) String shopName,
        @Size(max = 5000) String description,
        @NotBlank @Pattern(regexp = "^\\+?[0-9]{10,15}$") String contactNumber,
        @Email @Size(max = 254) String email,
        @NotNull @Positive Long shopCategoryId,
        @NotBlank @Size(max = 255) String address,
        @NotBlank @Size(max = 180) String area,
        @Size(max = 180) String landmark,
        @NotBlank @Size(max = 120) String city,
        @NotBlank @Size(max = 120) String state,
        @NotBlank @Pattern(regexp = "^[1-9][0-9]{5}$") String pincode,
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") @Digits(integer = 3, fraction = 7) BigDecimal latitude,
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") @Digits(integer = 3, fraction = 7) BigDecimal longitude,
        @NotNull @DecimalMin("0.01") @DecimalMax("9999.99") @Digits(integer = 4, fraction = 2)
        BigDecimal deliveryRadiusKm,
        @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal minimumOrderAmount,
        @Positive int estimatedDeliveryMinutes,
        LocalTime openingTime,
        LocalTime closingTime,
        @NotNull @Size(min = 7, max = 7) List<@Valid OperatingHoursRequest> operatingHours) {

    @AssertTrue(message = "Opening and closing times must both be absent or form a same-day range")
    public boolean isGeneralScheduleValid() {
        return openingTime == null && closingTime == null
                || openingTime != null && closingTime != null && openingTime.isBefore(closingTime);
    }
}
