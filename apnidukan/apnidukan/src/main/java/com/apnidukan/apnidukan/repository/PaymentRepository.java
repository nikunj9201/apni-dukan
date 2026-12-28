package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.Payment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    @EntityGraph(attributePaths = {"order", "order.shop"})
    Page<Payment> findAllByOrderByCreatedAtDesc(Pageable pageable);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.order.id = :orderId")
    Optional<Payment> findLockedByOrderId(@Param("orderId") Long orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"order", "order.customer", "order.shop", "order.shop.shopkeeper"})
    @Query("select p from Payment p where p.id = :paymentId")
    Optional<Payment> findLockedById(@Param("paymentId") Long paymentId);

    @EntityGraph(attributePaths = {"order"})
    Optional<Payment> findByOrder_IdAndOrder_Customer_User_Id(Long orderId, Long userId);

    @EntityGraph(attributePaths = {"order"})
    Optional<Payment> findByIdAndOrder_Customer_User_Id(Long paymentId, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Payment> findByGatewayAndGatewayOrderId(String gateway, String gatewayOrderId);

    boolean existsByOrder_IdAndPaymentStatus(Long orderId, String paymentStatus);
    boolean existsByGatewayAndGatewayOrderId(String gateway, String gatewayOrderId);
}
