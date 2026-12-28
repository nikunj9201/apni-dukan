package com.apnidukan.apnidukan.dto.response;

import java.util.Set;

public record UserResponse(
        Long id,
        String fullName,
        String email,
        String mobileNumber,
        boolean emailVerified,
        boolean mobileVerified,
        String accountStatus,
        Set<String> roles) {
}
