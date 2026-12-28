package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.OrderItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    @EntityGraph(attributePaths = {"product"})
    List<OrderItem> findAllByOrder_IdOrderByIdAsc(Long orderId);

    @EntityGraph(attributePaths = {"product"})
    List<OrderItem> findAllByOrder_IdInOrderByOrder_IdAscIdAsc(List<Long> orderIds);
}
