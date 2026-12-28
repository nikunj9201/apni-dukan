package com.apnidukan.apnidukan.dto.response;

import com.apnidukan.apnidukan.enums.CustomerAddressType;

import java.math.BigDecimal;

public record CustomerAddressResponse(
        Long id,
        CustomerAddressType addressType,
        String houseNumber,
        String street,
        String area,
        String landmark,
        String city,
        String state,
        String pincode,
        BigDecimal latitude,
        BigDecimal longitude,
        boolean isDefault) {
}
