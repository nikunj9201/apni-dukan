package com.apnidukan.apnidukan.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;

public interface AdminMetricsRepository extends Repository<com.apnidukan.apnidukan.entity.User, Long> {
    @Query(value = "select count(distinct ur.user_id) from user_roles ur "
            + "join roles r on r.id = ur.role_id where r.role_name = :roleName", nativeQuery = true)
    long countUsersByRole(@Param("roleName") String roleName);

    @Query(value = "select coalesce(sum(amount), 0) from payments where payment_status = 'CAPTURED'",
            nativeQuery = true)
    BigDecimal totalCapturedOrderRevenue();

    @Query(value = "select coalesce(sum(commission_amount), 0) from platform_commissions "
            + "where commission_status in ('EARNED', 'ADJUSTED')", nativeQuery = true)
    BigDecimal totalPlatformCommission();

    @Query(value = "select coalesce(sum(amount), 0) from subscription_payments "
            + "where payment_status = 'CAPTURED'", nativeQuery = true)
    BigDecimal totalSubscriptionRevenue();
}
