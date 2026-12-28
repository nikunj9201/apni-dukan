package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.Subscription;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Subscription s where s.shopkeeper.id = :shopkeeperId "
            + "and s.subscriptionStatus in ('ACTIVE', 'PENDING') order by s.createdAt desc")
    List<Subscription> findCurrentCandidatesLocked(@Param("shopkeeperId") Long shopkeeperId);

    @Query("select s from Subscription s join fetch s.plan where s.shopkeeper.user.id = :userId "
            + "and s.subscriptionStatus = 'ACTIVE' and (s.expiresAt is null or s.expiresAt > :now) "
            + "order by s.expiresAt desc")
    List<Subscription> findCurrentByUser(@Param("userId") Long userId, @Param("now") LocalDateTime now);

    @Query("select s from Subscription s join fetch s.plan join fetch s.shopkeeper "
            + "where s.shopkeeper.user.id = :userId order by s.createdAt desc")
    List<Subscription> findHistoryByUser(@Param("userId") Long userId);

    @Query("select s from Subscription s join fetch s.plan join fetch s.shopkeeper sk join fetch sk.user "
            + "where s.subscriptionStatus = 'ACTIVE' and s.expiresAt >= :from and s.expiresAt <= :to")
    List<Subscription> findExpiringBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Subscription s where s.id = :id")
    Optional<Subscription> findLockedById(@Param("id") Long id);

    @Query("select s from Subscription s join fetch s.plan join fetch s.shopkeeper sk join fetch sk.user "
            + "order by s.createdAt desc")
    Page<Subscription> findAllWithDetails(Pageable pageable);

    @Query("select s from Subscription s where s.subscriptionStatus = 'ACTIVE' and s.expiresAt <= :now")
    List<Subscription> findExpired(@Param("now") LocalDateTime now, Pageable pageable);
}
