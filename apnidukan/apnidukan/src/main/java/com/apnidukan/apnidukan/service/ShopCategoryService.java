package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.dto.request.ShopCategoryRequest;
import com.apnidukan.apnidukan.dto.response.ShopCategoryResponse;
import com.apnidukan.apnidukan.entity.ShopCategory;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.repository.ShopCategoryRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ShopCategoryService {
    private final ShopCategoryRepository categoryRepository;

    public ShopCategoryService(ShopCategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public List<ShopCategoryResponse> listActiveCategories() {
        return categoryRepository.findAllByActiveTrueOrderByNameAsc().stream()
                .map(this::toResponse).toList();
    }

    @Transactional
    public ShopCategoryResponse create(ShopCategoryRequest request) {
        String name = request.name().trim();
        if (categoryRepository.findByNameIgnoreCase(name).isPresent()) {
            throw duplicateCategory();
        }
        ShopCategory category = new ShopCategory();
        category.setName(name);
        category.setDescription(trimToNull(request.description()));
        category.setActive(request.active());
        try {
            return toResponse(categoryRepository.saveAndFlush(category));
        } catch (DataIntegrityViolationException exception) {
            throw duplicateCategory();
        }
    }

    @Transactional
    public ShopCategoryResponse update(Long categoryId, ShopCategoryRequest request) {
        ShopCategory category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SHOP_CATEGORY_NOT_FOUND",
                        "Shop category not found"));
        String name = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(name, categoryId)) {
            throw duplicateCategory();
        }
        category.setName(name);
        category.setDescription(trimToNull(request.description()));
        category.setActive(request.active());
        try {
            return toResponse(categoryRepository.saveAndFlush(category));
        } catch (DataIntegrityViolationException exception) {
            throw duplicateCategory();
        }
    }

    @Transactional
    public void deactivate(Long categoryId) {
        ShopCategory category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SHOP_CATEGORY_NOT_FOUND",
                        "Shop category not found"));
        category.setActive(false);
    }

    private ShopCategoryResponse toResponse(ShopCategory category) {
        return new ShopCategoryResponse(category.getId(), category.getName(),
                category.getDescription(), category.isActive());
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private ApiException duplicateCategory() {
        return new ApiException(HttpStatus.CONFLICT, "SHOP_CATEGORY_EXISTS",
                "A shop category with that name already exists");
    }
}
