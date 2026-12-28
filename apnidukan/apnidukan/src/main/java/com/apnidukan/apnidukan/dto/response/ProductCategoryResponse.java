package com.apnidukan.apnidukan.dto.response;

public record ProductCategoryResponse(
        Long categoryId,
        String name,
        String description,
        Long parentCategoryId,
        boolean active) {
}
