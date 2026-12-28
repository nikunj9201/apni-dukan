package com.apnidukan.apnidukan.dto.response;

import java.time.LocalDateTime;

public record AdminAuditLogResponse(Long id, Long actorUserId, String actorEmail, String action,
                                    String entityType, Long entityId, String oldValues, String newValues,
                                    LocalDateTime createdAt) {
}
