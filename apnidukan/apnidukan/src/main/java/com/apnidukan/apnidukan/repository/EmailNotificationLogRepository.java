package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.EmailNotificationLog;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Modifying;

import java.util.Optional;

public interface EmailNotificationLogRepository extends JpaRepository<EmailNotificationLog, Long> {
    boolean existsByIdempotencyKey(String idempotencyKey);
    Optional<EmailNotificationLog> findByIdempotencyKey(String idempotencyKey);

    @Modifying
    @Query(value = "INSERT IGNORE INTO email_notification_logs "
            + "(recipient_email, notification_type, subject, delivery_status, reference_type, reference_id, "
            + "idempotency_key) VALUES (:recipient, :type, :subject, 'PENDING', :referenceType, :referenceId, :key)",
            nativeQuery = true)
    int claimNotification(@Param("recipient") String recipient, @Param("type") String type,
                          @Param("subject") String subject, @Param("referenceType") String referenceType,
                          @Param("referenceId") Long referenceId, @Param("key") String key);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from EmailNotificationLog n where n.id = :id")
    Optional<EmailNotificationLog> findByIdForUpdate(@Param("id") Long id);
}
