package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.SubscriptionPayment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;

public interface SubscriptionPaymentRepository extends JpaRepository<SubscriptionPayment, Long> {
    @org.springframework.data.jpa.repository.Query(value = "select coalesce(sum(amount), 0) "
            + "from subscription_payments where payment_status = 'CAPTURED'", nativeQuery = true)
    java.math.BigDecimal sumCapturedSubscriptionPayments();

    @EntityGraph(attributePaths = {"subscription", "subscription.plan"})
    Page<SubscriptionPayment> findAllByOrderByCreatedAtDesc(Pageable pageable);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from SubscriptionPayment p join fetch p.subscription s join fetch s.plan "
            + "where p.gatewayOrderId = :gatewayOrderId")
    Optional<SubscriptionPayment> findLockedByGatewayOrderId(@Param("gatewayOrderId") String gatewayOrderId);

    Optional<SubscriptionPayment> findByGatewayOrderId(String gatewayOrderId);
    boolean existsByGatewayOrderId(String gatewayOrderId);
    List<SubscriptionPayment> findAllBySubscription_IdOrderByCreatedAtDesc(Long subscriptionId);
}
