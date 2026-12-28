package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.ShopCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ShopCategoryRepository extends JpaRepository<ShopCategory, Long> {
    List<ShopCategory> findAllByActiveTrueOrderByNameAsc();

    Optional<ShopCategory> findByIdAndActiveTrue(Long id);

    Optional<ShopCategory> findByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
