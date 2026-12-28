package com.apnidukan.apnidukan.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AdminCouponResponse(Long couponId, String code, String description, String discountType,
                                  BigDecimal discountValue, BigDecimal maximumDiscount,
                                  BigDecimal minimumOrderAmount, LocalDateTime startsAt,
                                  LocalDateTime expiresAt, Integer usageLimit, int usageCount, boolean active) {
}
