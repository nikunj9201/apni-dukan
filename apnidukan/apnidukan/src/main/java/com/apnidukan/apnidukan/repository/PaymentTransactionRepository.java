package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.PaymentTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {
    @EntityGraph(attributePaths = {"payment", "payment.order"})
    Page<PaymentTransaction> findAllByTransactionTypeOrderByCreatedAtDesc(String transactionType,
                                                                           Pageable pageable);
    List<PaymentTransaction> findAllByPayment_IdOrderByCreatedAtAscIdAsc(Long paymentId);
    boolean existsByPayment_IdAndTransactionTypeAndGatewayReference(
            Long paymentId, String transactionType, String gatewayReference);
    boolean existsByPayment_IdAndTransactionTypeAndGatewayTransactionId(
            Long paymentId, String transactionType, String gatewayTransactionId);
    boolean existsByPayment_IdAndGatewayTransactionId(Long paymentId, String gatewayTransactionId);
    Optional<PaymentTransaction> findByPayment_IdAndTransactionTypeAndGatewayReference(
            Long paymentId, String transactionType, String gatewayReference);
}
