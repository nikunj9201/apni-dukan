package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.PlatformCommission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;

public interface PlatformCommissionRepository extends JpaRepository<PlatformCommission, Long> {
    Optional<PlatformCommission> findByPayment_Id(Long paymentId);
    @EntityGraph(attributePaths = {"payment", "order"})
    Page<PlatformCommission> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @org.springframework.data.jpa.repository.Query(value = "select coalesce(sum(commission_amount), 0) "
            + "from platform_commissions where commission_status in ('EARNED', 'ADJUSTED')", nativeQuery = true)
    java.math.BigDecimal sumCommissionRevenue();
}
