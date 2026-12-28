package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.PaymentSettlement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;

public interface PaymentSettlementRepository extends JpaRepository<PaymentSettlement, Long> {
    Optional<PaymentSettlement> findByPayment_Id(Long paymentId);
    boolean existsByIdempotencyKey(String idempotencyKey);
    @EntityGraph(attributePaths = {"payment", "payment.order"})
    Page<PaymentSettlement> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
