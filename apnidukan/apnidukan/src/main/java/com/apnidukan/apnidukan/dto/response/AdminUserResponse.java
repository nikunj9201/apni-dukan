package com.apnidukan.apnidukan.dto.response;

import java.time.LocalDateTime;
import java.util.Set;

public record AdminUserResponse(Long userId, String fullName, String email, String mobileNumber,
                               String accountStatus, boolean emailVerified, Set<String> roles,
                               LocalDateTime createdAt) {
}
