package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.ProductCategory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductCategoryRepository extends JpaRepository<ProductCategory, Long> {
    @EntityGraph(attributePaths = "parentCategory")
    List<ProductCategory> findAllByActiveTrueOrderByNameAsc();

    @EntityGraph(attributePaths = "parentCategory")
    Optional<ProductCategory> findByIdAndActiveTrue(Long id);

    Optional<ProductCategory> findByParentCategoryIsNullAndNameIgnoreCase(String name);

    boolean existsByParentCategoryIsNullAndNameIgnoreCaseAndIdNot(String name, Long id);
}
