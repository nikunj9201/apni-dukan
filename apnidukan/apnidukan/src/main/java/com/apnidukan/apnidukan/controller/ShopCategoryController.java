package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.request.ShopCategoryRequest;
import com.apnidukan.apnidukan.dto.response.ShopCategoryResponse;
import com.apnidukan.apnidukan.service.ShopCategoryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Validated
public class ShopCategoryController {
    private final ShopCategoryService categoryService;

    public ShopCategoryController(ShopCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping("/api/v1/shop-categories")
    public List<ShopCategoryResponse> listActive() {
        return categoryService.listActiveCategories();
    }

    @PostMapping("/api/v1/admin/shop-categories")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public ShopCategoryResponse create(@Valid @RequestBody ShopCategoryRequest request) {
        return categoryService.create(request);
    }

    @PutMapping("/api/v1/admin/shop-categories/{categoryId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ShopCategoryResponse update(@PathVariable @Positive Long categoryId,
                                       @Valid @RequestBody ShopCategoryRequest request) {
        return categoryService.update(categoryId, request);
    }

    @DeleteMapping("/api/v1/admin/shop-categories/{categoryId}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@PathVariable @Positive Long categoryId) {
        categoryService.deactivate(categoryId);
    }
}
