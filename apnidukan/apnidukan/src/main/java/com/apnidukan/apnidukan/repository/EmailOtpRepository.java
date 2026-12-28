package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.EmailOtp;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface EmailOtpRepository extends JpaRepository<EmailOtp, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<EmailOtp> findFirstByUser_IdAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(Long userId, String purpose);

    Optional<EmailOtp> findFirstByUser_IdAndPurposeOrderByCreatedAtDesc(Long userId, String purpose);

    @Modifying
    @Query("update EmailOtp o set o.expiresAt = :now "
            + "where o.user.id = :userId and o.purpose = :purpose "
            + "and o.consumedAt is null and o.expiresAt > :now")
    int expireActiveOtps(@Param("userId") Long userId, @Param("purpose") String purpose,
                         @Param("now") LocalDateTime now);
}
