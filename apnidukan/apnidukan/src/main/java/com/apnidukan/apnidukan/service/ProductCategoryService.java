package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.dto.request.ProductCategoryCreateRequest;
import com.apnidukan.apnidukan.dto.request.ProductCategoryUpdateRequest;
import com.apnidukan.apnidukan.dto.response.ProductCategoryResponse;
import com.apnidukan.apnidukan.entity.ProductCategory;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.repository.ProductCategoryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProductCategoryService {
    private final ProductCategoryRepository categoryRepository;

    public ProductCategoryService(ProductCategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public List<ProductCategoryResponse> listActive() {
        return categoryRepository.findAllByActiveTrueOrderByNameAsc().stream()
                .map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public ProductCategoryResponse getActive(Long categoryId) {
        ProductCategory category = categoryRepository.findByIdAndActiveTrue(categoryId)
                .orElseThrow(this::categoryNotFound);
        return response(category);
    }

    @Transactional
    public ProductCategoryResponse create(ProductCategoryCreateRequest request) {
        String name = request.name().trim();
        if (categoryRepository.findByParentCategoryIsNullAndNameIgnoreCase(name).isPresent()) {
            throw duplicateCategory();
        }
        ProductCategory category = new ProductCategory();
        category.setName(name);
        category.setDescription(trimToNull(request.description()));
        category.setActive(true);
        return response(categoryRepository.saveAndFlush(category));
    }

    @Transactional
    public ProductCategoryResponse update(Long categoryId, ProductCategoryUpdateRequest request) {
        ProductCategory category = categoryRepository.findById(categoryId)
                .orElseThrow(this::categoryNotFound);
        String name = request.name().trim();
        if (categoryRepository.existsByParentCategoryIsNullAndNameIgnoreCaseAndIdNot(name, categoryId)) {
            throw duplicateCategory();
        }
        category.setName(name);
        category.setDescription(trimToNull(request.description()));
        return response(categoryRepository.saveAndFlush(category));
    }

    @Transactional
    public ProductCategoryResponse setActive(Long categoryId, boolean active) {
        ProductCategory category = categoryRepository.findById(categoryId)
                .orElseThrow(this::categoryNotFound);
        category.setActive(active);
        return response(category);
    }

    private ProductCategoryResponse response(ProductCategory category) {
        return new ProductCategoryResponse(category.getId(), category.getName(), category.getDescription(),
                category.getParentCategory() == null ? null : category.getParentCategory().getId(),
                category.isActive());
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private ApiException categoryNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "PRODUCT_CATEGORY_NOT_FOUND",
                "Product category not found");
    }

    private ApiException duplicateCategory() {
        return new ApiException(HttpStatus.CONFLICT, "PRODUCT_CATEGORY_EXISTS",
                "A top-level product category with that name already exists");
    }
}
