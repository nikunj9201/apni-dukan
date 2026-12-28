package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.response.NearbyProductResponse;
import com.apnidukan.apnidukan.dto.response.PublicProductResponse;
import com.apnidukan.apnidukan.service.ProductService;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.data.domain.Page;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@Validated
public class PublicProductController {
    private final ProductService productService;

    public PublicProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping("/api/v1/shops/{shopId}/products")
    public Page<PublicProductResponse> shopProducts(
            @PathVariable @Positive Long shopId,
            @RequestParam(required = false) @Positive Long categoryId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "name") String sortBy,
            @RequestParam(defaultValue = "0") @PositiveOrZero int page,
            @RequestParam(defaultValue = "20") @Positive int size) {
        return productService.listPublicShopProducts(shopId, categoryId, keyword, sortBy, page, size);
    }

    @GetMapping("/api/v1/shops/{shopId}/products/{productId}")
    public PublicProductResponse shopProduct(@PathVariable @Positive Long shopId,
                                             @PathVariable @Positive Long productId) {
        return productService.getPublicShopProduct(shopId, productId);
    }

    @GetMapping("/api/v1/products/nearby")
    public Page<NearbyProductResponse> nearbyProducts(
            @RequestParam @DecimalMin("-90.0") @DecimalMax("90.0") double latitude,
            @RequestParam @DecimalMin("-180.0") @DecimalMax("180.0") double longitude,
            @RequestParam(defaultValue = "1.0") @DecimalMin("0.01") @DecimalMax("500.0") double radiusKm,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @Positive Long categoryId,
            @RequestParam(required = false) @DecimalMin("0.00") BigDecimal minPrice,
            @RequestParam(required = false) @DecimalMin("0.00") BigDecimal maxPrice,
            @RequestParam(defaultValue = "distance") String sortBy,
            @RequestParam(defaultValue = "0") @PositiveOrZero int page,
            @RequestParam(defaultValue = "20") @Positive int size) {
        return productService.findNearby(latitude, longitude, radiusKm, keyword, categoryId,
                minPrice, maxPrice, sortBy, page, size);
    }
}
