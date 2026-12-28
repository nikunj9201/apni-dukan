package com.apnidukan.apnidukan.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AdminOrderResponse(Long orderId, String orderNumber, Long shopId, String shopName,
                                 Long customerId, String customerName, String orderStatus,
                                 String paymentStatus, BigDecimal totalAmount, LocalDateTime createdAt) {
}
