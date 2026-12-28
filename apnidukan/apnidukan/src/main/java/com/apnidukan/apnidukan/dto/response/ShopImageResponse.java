package com.apnidukan.apnidukan.dto.response;

public record ShopImageResponse(
        String imageType,
        String imageUrl,
        String thumbnailUrl,
        String contentType,
        long fileSize,
        int width,
        int height) {
}
