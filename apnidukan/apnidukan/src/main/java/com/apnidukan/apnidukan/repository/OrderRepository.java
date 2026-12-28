package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.Order;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.time.LocalDateTime;

public interface OrderRepository extends JpaRepository<Order, Long> {
    @EntityGraph(attributePaths = {"shop", "customer", "customer.user"})
    @Query("""
            select o from Order o
            where (:orderNumber is null or lower(o.orderNumber) like lower(concat('%', :orderNumber, '%')))
              and (:shopId is null or o.shop.id = :shopId)
              and (:status is null or o.orderStatus = :status)
              and (:fromDate is null or o.createdAt >= :fromDate)
              and (:toDate is null or o.createdAt < :toDate)
            order by o.createdAt desc
            """)
    Page<Order> adminSearch(@Param("orderNumber") String orderNumber, @Param("shopId") Long shopId,
                            @Param("status") String status, @Param("fromDate") LocalDateTime fromDate,
                            @Param("toDate") LocalDateTime toDate, Pageable pageable);

    @Query(value = "select count(*) from orders", nativeQuery = true)
    long countAllOrders();

    @Query(value = "select coalesce(sum(total_amount), 0) from orders where payment_status = 'PAID' "
            + "and order_status = 'DELIVERED'", nativeQuery = true)
    java.math.BigDecimal sumPaidDeliveredRevenue();

    @Query(value = "select coalesce(sum(platform_commission), 0) from orders "
            + "where payment_status = 'PAID' and order_status = 'DELIVERED'", nativeQuery = true)
    java.math.BigDecimal sumPaidDeliveredCommission();

    @Query(value = "select count(*) from orders where shop_id = :shopId", nativeQuery = true)
    long countShopOrders(@Param("shopId") Long shopId);

    @Query(value = "select coalesce(sum(total_amount), 0) from orders where shop_id = :shopId "
            + "and payment_status = 'PAID' and order_status = 'DELIVERED'", nativeQuery = true)
    java.math.BigDecimal sumShopRevenue(@Param("shopId") Long shopId);

    @EntityGraph(attributePaths = {"shop"})
    Optional<Order> findByIdAndCustomer_Id(Long orderId, Long customerId);

    @EntityGraph(attributePaths = {"shop"})
    Page<Order> findAllByCustomer_IdOrderByCreatedAtDesc(Long customerId, Pageable pageable);

    @EntityGraph(attributePaths = {"shop"})
    Page<Order> findAllByShop_Shopkeeper_User_IdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    @EntityGraph(attributePaths = {"shop"})
    Page<Order> findAllByShop_Shopkeeper_User_IdAndOrderStatusInOrderByCreatedAtDesc(
            Long userId, java.util.Collection<String> statuses, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :orderId")
    Optional<Order> findLockedById(@Param("orderId") Long orderId);

    @EntityGraph(attributePaths = {"shop"})
    Optional<Order> findByIdAndShop_Shopkeeper_User_Id(Long orderId, Long userId);

    boolean existsByOrderNumber(String orderNumber);
}
