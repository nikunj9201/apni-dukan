package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.request.ShopRegistrationRequest;
import com.apnidukan.apnidukan.dto.request.ShopStatusRequest;
import com.apnidukan.apnidukan.dto.request.ShopUpdateRequest;
import com.apnidukan.apnidukan.dto.response.NearbyShopResponse;
import com.apnidukan.apnidukan.dto.response.ShopResponse;
import com.apnidukan.apnidukan.enums.ShopStatus;
import com.apnidukan.apnidukan.security.UserPrincipal;
import com.apnidukan.apnidukan.service.ShopService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/v1/shops")
public class ShopController {
    private final ShopService shopService;

    public ShopController(ShopService shopService) {
        this.shopService = shopService;
    }

    @PostMapping
    @PreAuthorize("hasRole('SHOPKEEPER')")
    @ResponseStatus(HttpStatus.CREATED)
    public ShopResponse register(@AuthenticationPrincipal UserPrincipal principal,
                                 @Valid @RequestBody ShopRegistrationRequest request) {
        return shopService.registerShop(principal.id(), request);
    }

    @GetMapping("/nearby")
    public Page<NearbyShopResponse> nearby(
            @RequestParam @DecimalMin("-90.0") @DecimalMax("90.0") double latitude,
            @RequestParam @DecimalMin("-180.0") @DecimalMax("180.0") double longitude,
            @RequestParam(defaultValue = "1.0") @DecimalMin("0.01") @DecimalMax("500.0") double radiusKm,
            @RequestParam(required = false) @Positive Long categoryId,
            @RequestParam(required = false) ShopStatus status,
            @RequestParam(defaultValue = "distance") String sortBy,
            @RequestParam(defaultValue = "0") @PositiveOrZero int page,
            @RequestParam(defaultValue = "20") @Positive int size) {
        return shopService.findNearby(latitude, longitude, radiusKm, categoryId, status, sortBy, page, size);
    }

    @GetMapping("/{shopId}")
    public ShopResponse getPublicShop(@PathVariable @Positive Long shopId) {
        return shopService.getPublicShop(shopId);
    }

}
