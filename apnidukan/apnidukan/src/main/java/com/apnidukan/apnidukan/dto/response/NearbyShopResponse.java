package com.apnidukan.apnidukan.dto.response;

import java.math.BigDecimal;
import java.time.LocalTime;

public record NearbyShopResponse(
        Long shopId,
        String shopName,
        String description,
        String shopCategory,
        String address,
        String area,
        String city,
        BigDecimal latitude,
        BigDecimal longitude,
        String shopStatus,
        BigDecimal distanceKm,
        BigDecimal deliveryRadiusKm,
        boolean deliverable,
        BigDecimal minimumOrderAmount,
        int estimatedDeliveryMinutes,
        LocalTime openingTime,
        LocalTime closingTime) {
}
