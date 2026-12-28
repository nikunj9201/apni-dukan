package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.SubscriptionPlan;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SubscriptionPlanRepository extends JpaRepository<SubscriptionPlan, Long> {
    boolean existsByPlanCodeIgnoreCase(String planCode);
    boolean existsByPlanCodeIgnoreCaseAndIdNot(String planCode, Long id);
    List<SubscriptionPlan> findAllByActiveTrueOrderByPriceAsc();
    Page<SubscriptionPlan> findAllByOrderByCreatedAtDesc(Pageable pageable);
    Optional<SubscriptionPlan> findByIdAndActiveTrue(Long id);
}
