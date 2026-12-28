package com.apnidukan.apnidukan.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AdminFinancialRecordResponse(Long id, Long orderId, String reference, String recordType,
                                           String status, BigDecimal amount, LocalDateTime createdAt) {
}
