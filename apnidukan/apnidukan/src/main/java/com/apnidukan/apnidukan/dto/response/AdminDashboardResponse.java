package com.apnidukan.apnidukan.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record AdminDashboardResponse(
        long totalCustomers,
        long totalShopkeepers,
        long totalShops,
        long pendingShops,
        long approvedShops,
        long suspendedShops,
        long totalProducts,
        long totalOrders,
        BigDecimal totalRevenue,
        BigDecimal platformCommission,
        BigDecimal subscriptionRevenue,
        List<AdminAuditLogResponse> recentActivities) {
}
