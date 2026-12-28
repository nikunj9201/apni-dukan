package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.ProductImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductImageRepository extends JpaRepository<ProductImage, Long> {
    long countByProduct_Id(Long productId);

    List<ProductImage> findAllByProduct_IdOrderByPrimaryDescDisplayOrderAscIdAsc(Long productId);

    List<ProductImage> findAllByProduct_IdInOrderByProduct_IdAscPrimaryDescDisplayOrderAscIdAsc(
            List<Long> productIds);
}
