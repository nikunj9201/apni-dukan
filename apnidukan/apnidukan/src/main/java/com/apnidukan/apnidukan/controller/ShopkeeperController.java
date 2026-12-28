package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.request.ShopkeeperProfileUpdateRequest;
import com.apnidukan.apnidukan.dto.response.ShopkeeperProfileResponse;
import com.apnidukan.apnidukan.security.UserPrincipal;
import com.apnidukan.apnidukan.service.ShopkeeperProfileService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/shopkeepers/me")
@PreAuthorize("hasRole('SHOPKEEPER')")
public class ShopkeeperController {
    private final ShopkeeperProfileService shopkeeperProfileService;

    public ShopkeeperController(ShopkeeperProfileService shopkeeperProfileService) {
        this.shopkeeperProfileService = shopkeeperProfileService;
    }

    @GetMapping
    public ShopkeeperProfileResponse getProfile(@AuthenticationPrincipal UserPrincipal principal) {
        return shopkeeperProfileService.getProfile(principal.id());
    }

    @PutMapping
    public ShopkeeperProfileResponse updateProfile(@AuthenticationPrincipal UserPrincipal principal,
                                                   @Valid @RequestBody ShopkeeperProfileUpdateRequest request) {
        return shopkeeperProfileService.updateProfile(principal.id(), request);
    }
}
