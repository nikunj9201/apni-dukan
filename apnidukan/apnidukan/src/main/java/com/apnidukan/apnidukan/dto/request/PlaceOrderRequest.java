package com.apnidukan.apnidukan.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

public record PlaceOrderRequest(
        @NotNull @Positive Long addressId,
        @Size(max = 1000) String customerNotes,
        @Pattern(regexp = "ONLINE|CASH_ON_DELIVERY") 
        String paymentMethod) {
}
