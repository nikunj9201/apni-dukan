package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.request.ProductCategoryCreateRequest;
import com.apnidukan.apnidukan.dto.request.ProductCategoryStatusRequest;
import com.apnidukan.apnidukan.dto.request.ProductCategoryUpdateRequest;
import com.apnidukan.apnidukan.dto.response.ProductCategoryResponse;
import com.apnidukan.apnidukan.service.ProductCategoryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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
@RequestMapping("/api/v1")
public class ProductCategoryController {
    private final ProductCategoryService categoryService;

    public ProductCategoryController(ProductCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping("/product-categories")
    public List<ProductCategoryResponse> listActive() {
        return categoryService.listActive();
    }

    @GetMapping("/product-categories/{categoryId}")
    public ProductCategoryResponse getActive(@PathVariable @Positive Long categoryId) {
        return categoryService.getActive(categoryId);
    }

    @PostMapping("/admin/product-categories")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductCategoryResponse create(@Valid @RequestBody ProductCategoryCreateRequest request) {
        return categoryService.create(request);
    }

    @PutMapping("/admin/product-categories/{categoryId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ProductCategoryResponse update(@PathVariable @Positive Long categoryId,
                                          @Valid @RequestBody ProductCategoryUpdateRequest request) {
        return categoryService.update(categoryId, request);
    }

    @PatchMapping("/admin/product-categories/{categoryId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ProductCategoryResponse setStatus(@PathVariable @Positive Long categoryId,
                                             @Valid @RequestBody ProductCategoryStatusRequest request) {
        return categoryService.setActive(categoryId, request.active());
    }
}
