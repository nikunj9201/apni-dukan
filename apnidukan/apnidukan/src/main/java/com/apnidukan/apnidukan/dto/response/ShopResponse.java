package com.apnidukan.apnidukan.dto.response;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;

public record ShopResponse(
        Long shopId,
        String shopName,
        String description,
        String contactNumber,
        String email,
        Long shopCategoryId,
        String shopCategory,
        String address,
        String area,
        String landmark,
        String city,
        String state,
        String pincode,
        BigDecimal latitude,
        BigDecimal longitude,
        String shopStatus,
        String approvalStatus,
        String rejectionReason,
        BigDecimal deliveryRadiusKm,
        BigDecimal minimumOrderAmount,
        int estimatedDeliveryMinutes,
        LocalTime openingTime,
        LocalTime closingTime,
        List<OperatingHoursResponse> operatingHours,
        String logoUrl,
        String logoThumbnailUrl,
        String coverImageUrl,
        String coverThumbnailUrl) {
}
