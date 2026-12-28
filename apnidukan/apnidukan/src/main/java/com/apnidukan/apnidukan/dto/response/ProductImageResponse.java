package com.apnidukan.apnidukan.dto.response;

public record ProductImageResponse(
        Long imageId,
        String imageUrl,
        int displayOrder,
        boolean primary,
        String thumbnailUrl,
        String mediumUrl,
        String contentType,
        Long fileSize,
        Integer width,
        Integer height) {
}
