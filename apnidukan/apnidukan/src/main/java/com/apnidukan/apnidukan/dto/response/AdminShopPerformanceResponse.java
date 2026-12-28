package com.apnidukan.apnidukan.dto.response;

import java.math.BigDecimal;

public record AdminShopPerformanceResponse(Long shopId, String shopName, long totalOrders,
                                           long totalProducts, BigDecimal deliveredRevenue) {
}
