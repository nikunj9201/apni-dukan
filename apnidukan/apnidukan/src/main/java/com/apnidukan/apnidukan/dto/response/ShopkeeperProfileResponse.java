package com.apnidukan.apnidukan.dto.response;

public record ShopkeeperProfileResponse(
        Long id,
        String businessName,
        String verificationStatus,
        UserResponse user) {
}
