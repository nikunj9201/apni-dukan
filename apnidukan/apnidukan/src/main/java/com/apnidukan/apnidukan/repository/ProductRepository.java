package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.Product;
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
import java.util.Collection;
import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {
    long countByIdIsNotNull();
    long countByShop_Id(Long shopId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id in :productIds order by p.id")
    List<Product> findLockedByIdsOrderById(@Param("productIds") Collection<Long> productIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :productId and p.shop.id = :shopId")
    Optional<Product> findLockedByIdAndShopId(@Param("productId") Long productId,
                                              @Param("shopId") Long shopId);

    @EntityGraph(attributePaths = "category")
    Optional<Product> findByIdAndShop_Id(Long productId, Long shopId);

    @EntityGraph(attributePaths = "category")
    @Query("""
            select p from Product p
            where p.shop.id = :shopId
              and (:categoryId is null or p.category.id = :categoryId)
              and (:productStatus is null or p.productStatus = :productStatus)
              and (:keyword is null
                   or lower(p.productName) like lower(concat('%', :keyword, '%'))
                   or lower(p.sku) like lower(concat('%', :keyword, '%'))
                   or lower(coalesce(p.barcode, '')) like lower(concat('%', :keyword, '%')))
            """)
    Page<Product> findManagementProducts(
            @Param("shopId") Long shopId,
            @Param("categoryId") Long categoryId,
            @Param("productStatus") String productStatus,
            @Param("keyword") String keyword,
            Pageable pageable);

    @EntityGraph(attributePaths = {"category", "shop"})
    @Query("""
            select p from Product p
            where p.id = :productId and p.shop.id = :shopId
              and p.productStatus = 'ACTIVE'
              and p.category.active = true
              and p.shop.approvalStatus = 'APPROVED'
              and p.shop.category.active = true
            """)
    Optional<Product> findPublicProduct(@Param("shopId") Long shopId,
                                        @Param("productId") Long productId);

    @EntityGraph(attributePaths = "category")
    @Query("""
            select p from Product p
            where p.shop.id = :shopId
              and p.productStatus = 'ACTIVE'
              and p.category.active = true
              and p.shop.approvalStatus = 'APPROVED'
              and p.shop.category.active = true
              and (:categoryId is null or p.category.id = :categoryId)
              and (:keyword is null or lower(p.productName) like lower(concat('%', :keyword, '%')))
            """)
    Page<Product> findPublicShopProducts(@Param("shopId") Long shopId,
                                         @Param("categoryId") Long categoryId,
                                         @Param("keyword") String keyword,
                                         Pageable pageable);

    @Query(value = """
            SELECT p.id AS productId, p.product_name AS productName,
                   p.description AS description, p.brand AS brand,
                   pc.name AS category, p.mrp AS mrp, p.selling_price AS sellingPrice,
                   p.unit AS unit, s.id AS shopId, s.shop_name AS shopName,
                   s.shop_status AS shopStatus, s.delivery_radius_km AS deliveryRadiusKm,
                   (6371.0 * 2.0 * ASIN(SQRT(LEAST(1.0, GREATEST(0.0,
                       POWER(SIN(RADIANS(s.latitude - :latitude) / 2.0), 2)
                       + COS(RADIANS(:latitude)) * COS(RADIANS(s.latitude))
                       * POWER(SIN(RADIANS(s.longitude - :longitude) / 2.0), 2)
                   ))))) AS distanceKm,
                   (6371.0 * 2.0 * ASIN(SQRT(LEAST(1.0, GREATEST(0.0,
                       POWER(SIN(RADIANS(s.latitude - :latitude) / 2.0), 2)
                       + COS(RADIANS(:latitude)) * COS(RADIANS(s.latitude))
                       * POWER(SIN(RADIANS(s.longitude - :longitude) / 2.0), 2)
                   ))))) <= s.delivery_radius_km AS deliverable
            FROM products p
            JOIN product_categories pc ON pc.id = p.category_id AND pc.active = TRUE
            JOIN shops s ON s.id = p.shop_id AND s.approval_status = 'APPROVED'
            JOIN shop_categories sc ON sc.id = s.shop_category_id AND sc.active = TRUE
            WHERE p.product_status = 'ACTIVE'
              AND s.latitude BETWEEN :minLatitude AND :maxLatitude
              AND ((:crossesDateline = FALSE AND s.longitude BETWEEN :minLongitude AND :maxLongitude)
                   OR (:crossesDateline = TRUE
                    AND (s.longitude >= :minLongitude OR s.longitude <= :maxLongitude)))
              AND (:categoryId IS NULL OR p.category_id = :categoryId)
              AND (:minPrice IS NULL OR p.selling_price >= :minPrice)
              AND (:maxPrice IS NULL OR p.selling_price <= :maxPrice)
              AND (:keyword IS NULL
                   OR LOWER(p.product_name) LIKE CONCAT('%', LOWER(:keyword), '%')
                   OR LOWER(COALESCE(p.brand, '')) LIKE CONCAT('%', LOWER(:keyword), '%'))
              AND (6371.0 * 2.0 * ASIN(SQRT(LEAST(1.0, GREATEST(0.0,
                   POWER(SIN(RADIANS(s.latitude - :latitude) / 2.0), 2)
                   + COS(RADIANS(:latitude)) * COS(RADIANS(s.latitude))
                   * POWER(SIN(RADIANS(s.longitude - :longitude) / 2.0), 2)
              ))))) <= :radiusKm
            ORDER BY
              CASE WHEN :sortBy = 'name' THEN p.product_name END ASC,
              CASE WHEN :sortBy = 'price' THEN p.selling_price END ASC,
              CASE WHEN :sortBy = 'distance' THEN distanceKm END ASC,
              p.id ASC
            """,
            countQuery = """
            SELECT COUNT(*)
            FROM products p
            JOIN product_categories pc ON pc.id = p.category_id AND pc.active = TRUE
            JOIN shops s ON s.id = p.shop_id AND s.approval_status = 'APPROVED'
            JOIN shop_categories sc ON sc.id = s.shop_category_id AND sc.active = TRUE
            WHERE p.product_status = 'ACTIVE'
              AND s.latitude BETWEEN :minLatitude AND :maxLatitude
              AND ((:crossesDateline = FALSE AND s.longitude BETWEEN :minLongitude AND :maxLongitude)
                   OR (:crossesDateline = TRUE
                    AND (s.longitude >= :minLongitude OR s.longitude <= :maxLongitude)))
              AND (:categoryId IS NULL OR p.category_id = :categoryId)
              AND (:minPrice IS NULL OR p.selling_price >= :minPrice)
              AND (:maxPrice IS NULL OR p.selling_price <= :maxPrice)
              AND (:keyword IS NULL
                   OR LOWER(p.product_name) LIKE CONCAT('%', LOWER(:keyword), '%')
                   OR LOWER(COALESCE(p.brand, '')) LIKE CONCAT('%', LOWER(:keyword), '%'))
              AND (6371.0 * 2.0 * ASIN(SQRT(LEAST(1.0, GREATEST(0.0,
                   POWER(SIN(RADIANS(s.latitude - :latitude) / 2.0), 2)
                   + COS(RADIANS(:latitude)) * COS(RADIANS(s.latitude))
                   * POWER(SIN(RADIANS(s.longitude - :longitude) / 2.0), 2)
              ))))) <= :radiusKm
            """,
            nativeQuery = true)
    Page<NearbyProductProjection> findNearby(
            @Param("latitude") double latitude,
            @Param("longitude") double longitude,
            @Param("radiusKm") double radiusKm,
            @Param("minLatitude") double minLatitude,
            @Param("maxLatitude") double maxLatitude,
            @Param("minLongitude") double minLongitude,
            @Param("maxLongitude") double maxLongitude,
            @Param("crossesDateline") boolean crossesDateline,
            @Param("keyword") String keyword,
            @Param("categoryId") Long categoryId,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            @Param("sortBy") String sortBy,
            Pageable pageable);

    interface NearbyProductProjection {
        Long getProductId();
        String getProductName();
        String getDescription();
        String getBrand();
        String getCategory();
        BigDecimal getMrp();
        BigDecimal getSellingPrice();
        String getUnit();
        Long getShopId();
        String getShopName();
        String getShopStatus();
        BigDecimal getDeliveryRadiusKm();
        BigDecimal getDistanceKm();
        Boolean getDeliverable();
    }
}
