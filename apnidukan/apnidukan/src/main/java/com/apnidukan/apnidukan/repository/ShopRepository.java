package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.Shop;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;

public interface ShopRepository extends JpaRepository<Shop, Long> {
    long countByApprovalStatus(String approvalStatus);
    long countByShopStatus(String shopStatus);

    @EntityGraph(attributePaths = {"category", "shopkeeper"})
    Page<Shop> findAllByShopkeeper_IdOrderByCreatedAtDesc(Long shopkeeperId, Pageable pageable);

    @EntityGraph(attributePaths = {"category", "shopkeeper"})
    Optional<Shop> findByIdAndShopkeeper_Id(Long shopId, Long shopkeeperId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Shop s where s.id = :shopId and s.shopkeeper.user.id = :userId")
    Optional<Shop> findLockedByIdAndShopkeeperUserId(@Param("shopId") Long shopId,
                                                     @Param("userId") Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Shop s where s.id = :shopId and s.shopkeeper.id = :shopkeeperId")
    Optional<Shop> findLockedByIdAndShopkeeperId(@Param("shopId") Long shopId,
                                                  @Param("shopkeeperId") Long shopkeeperId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Shop s where s.id = :shopId")
    Optional<Shop> findByIdForUpdate(@Param("shopId") Long shopId);

    @EntityGraph(attributePaths = {"category", "shopkeeper"})
    @Query("select s from Shop s where s.id = :shopId and s.approvalStatus = 'APPROVED' "
            + "and s.category.active = true")
    Optional<Shop> findPublicById(@Param("shopId") Long shopId);

    @EntityGraph(attributePaths = {"category", "shopkeeper"})
    Page<Shop> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @EntityGraph(attributePaths = {"category", "shopkeeper"})
    Page<Shop> findAllByApprovalStatusOrderByCreatedAtDesc(String approvalStatus, Pageable pageable);

    @EntityGraph(attributePaths = {"category", "shopkeeper"})
    Optional<Shop> findDetailedById(Long id);

    @Query(value = """
            SELECT s.id AS shopId, s.shop_name AS shopName, s.description AS description,
                   c.name AS shopCategory, s.address AS address, s.area AS area, s.city AS city,
                   s.latitude AS latitude, s.longitude AS longitude, s.shop_status AS shopStatus,
                   s.delivery_radius_km AS deliveryRadiusKm,
                   (6371.0 * 2.0 * ASIN(SQRT(LEAST(1.0, GREATEST(0.0,
                       POWER(SIN(RADIANS(s.latitude - :latitude) / 2.0), 2)
                       + COS(RADIANS(:latitude)) * COS(RADIANS(s.latitude))
                       * POWER(SIN(RADIANS(s.longitude - :longitude) / 2.0), 2)
                   ))))) AS distanceKm,
                   (6371.0 * 2.0 * ASIN(SQRT(LEAST(1.0, GREATEST(0.0,
                       POWER(SIN(RADIANS(s.latitude - :latitude) / 2.0), 2)
                       + COS(RADIANS(:latitude)) * COS(RADIANS(s.latitude))
                       * POWER(SIN(RADIANS(s.longitude - :longitude) / 2.0), 2)
                   ))))) <= s.delivery_radius_km AS deliverable,
                   s.minimum_order_amount AS minimumOrderAmount,
                   s.estimated_delivery_minutes AS estimatedDeliveryMinutes,
                   s.opening_time AS openingTime, s.closing_time AS closingTime
            FROM shops s
            JOIN shop_categories c ON c.id = s.shop_category_id
            WHERE s.approval_status = 'APPROVED' AND c.active = TRUE
              AND s.latitude BETWEEN :minLatitude AND :maxLatitude
              AND ((:crossesDateline = FALSE
                    AND s.longitude BETWEEN :minLongitude AND :maxLongitude)
                   OR (:crossesDateline = TRUE
                    AND (s.longitude >= :minLongitude OR s.longitude <= :maxLongitude)))
              AND (:categoryId IS NULL OR s.shop_category_id = :categoryId)
              AND (:shopStatus IS NULL OR s.shop_status = :shopStatus)
              AND (6371.0 * 2.0 * ASIN(SQRT(LEAST(1.0, GREATEST(0.0,
                   POWER(SIN(RADIANS(s.latitude - :latitude) / 2.0), 2)
                   + COS(RADIANS(:latitude)) * COS(RADIANS(s.latitude))
                   * POWER(SIN(RADIANS(s.longitude - :longitude) / 2.0), 2)
              ))))) <= :radiusKm
            ORDER BY
              CASE WHEN :sortBy = 'name' THEN s.shop_name END ASC,
              CASE WHEN :sortBy <> 'name' THEN distanceKm END ASC,
              s.id ASC
            """,
            countQuery = """
            SELECT COUNT(*)
            FROM shops s
            JOIN shop_categories c ON c.id = s.shop_category_id
            WHERE s.approval_status = 'APPROVED' AND c.active = TRUE
              AND s.latitude BETWEEN :minLatitude AND :maxLatitude
              AND ((:crossesDateline = FALSE
                    AND s.longitude BETWEEN :minLongitude AND :maxLongitude)
                   OR (:crossesDateline = TRUE
                    AND (s.longitude >= :minLongitude OR s.longitude <= :maxLongitude)))
              AND (:categoryId IS NULL OR s.shop_category_id = :categoryId)
              AND (:shopStatus IS NULL OR s.shop_status = :shopStatus)
              AND (6371.0 * 2.0 * ASIN(SQRT(LEAST(1.0, GREATEST(0.0,
                   POWER(SIN(RADIANS(s.latitude - :latitude) / 2.0), 2)
                   + COS(RADIANS(:latitude)) * COS(RADIANS(s.latitude))
                   * POWER(SIN(RADIANS(s.longitude - :longitude) / 2.0), 2)
              ))))) <= :radiusKm
            """,
            nativeQuery = true)
    Page<NearbyShopProjection> findNearby(
            @Param("latitude") double latitude,
            @Param("longitude") double longitude,
            @Param("radiusKm") double radiusKm,
            @Param("minLatitude") double minLatitude,
            @Param("maxLatitude") double maxLatitude,
            @Param("minLongitude") double minLongitude,
            @Param("maxLongitude") double maxLongitude,
            @Param("crossesDateline") boolean crossesDateline,
            @Param("categoryId") Long categoryId,
            @Param("shopStatus") String shopStatus,
            @Param("sortBy") String sortBy,
            Pageable pageable);

    interface NearbyShopProjection {
        Long getShopId();
        String getShopName();
        String getDescription();
        String getShopCategory();
        String getAddress();
        String getArea();
        String getCity();
        BigDecimal getLatitude();
        BigDecimal getLongitude();
        String getShopStatus();
        BigDecimal getDistanceKm();
        BigDecimal getDeliveryRadiusKm();
        Boolean getDeliverable();
        BigDecimal getMinimumOrderAmount();
        Integer getEstimatedDeliveryMinutes();
        java.time.LocalTime getOpeningTime();
        java.time.LocalTime getClosingTime();
    }
}
