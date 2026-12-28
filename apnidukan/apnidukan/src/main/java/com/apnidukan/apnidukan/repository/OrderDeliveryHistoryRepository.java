package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.OrderDeliveryHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrderDeliveryHistoryRepository extends JpaRepository<OrderDeliveryHistory, Long> {
    List<OrderDeliveryHistory> findAllByOrder_IdOrderByCreatedAtAscIdAsc(Long orderId);
}
