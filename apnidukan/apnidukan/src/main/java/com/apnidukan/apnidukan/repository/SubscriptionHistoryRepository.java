package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.SubscriptionHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SubscriptionHistoryRepository extends JpaRepository<SubscriptionHistory, Long> {
    List<SubscriptionHistory> findAllBySubscription_IdOrderByCreatedAtAscIdAsc(Long subscriptionId);
}
