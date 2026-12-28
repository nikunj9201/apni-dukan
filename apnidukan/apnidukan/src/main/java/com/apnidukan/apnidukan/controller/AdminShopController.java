package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.request.ShopRejectionRequest;
import com.apnidukan.apnidukan.dto.response.ShopResponse;
import com.apnidukan.apnidukan.security.UserPrincipal;
import com.apnidukan.apnidukan.service.ShopService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@PreAuthorize("hasRole('ADMIN')")
@RequestMapping("/api/v1/admin/shops")
public class AdminShopController {
    private final ShopService shopService;

    public AdminShopController(ShopService shopService) {
        this.shopService = shopService;
    }

    @GetMapping("/pending")
    public Page<ShopResponse> pending(@RequestParam(defaultValue = "0") @PositiveOrZero int page,
                                      @RequestParam(defaultValue = "20") @Positive int size) {
        return shopService.getPendingAdminShops(page, size);
    }

    @GetMapping
    public Page<ShopResponse> list(@RequestParam(defaultValue = "0") @PositiveOrZero int page,
                                   @RequestParam(defaultValue = "20") @Positive int size) {
        return shopService.getAllAdminShops(page, size);
    }

    @GetMapping("/{shopId}")
    public ShopResponse get(@PathVariable @Positive Long shopId) {
        return shopService.getAdminShop(shopId);
    }

    @PatchMapping("/{shopId}/approve")
    public ShopResponse approve(@AuthenticationPrincipal UserPrincipal principal,
                                @PathVariable @Positive Long shopId) {
        return shopService.approveShop(principal.id(), shopId);
    }

    @PatchMapping("/{shopId}/reject")
    public ShopResponse reject(@AuthenticationPrincipal UserPrincipal principal,
                               @PathVariable @Positive Long shopId,
                               @Valid @RequestBody ShopRejectionRequest request) {
        return shopService.rejectShop(principal.id(), shopId, request.reason());
    }

    @PatchMapping("/{shopId}/suspend")
    public ShopResponse suspend(@AuthenticationPrincipal UserPrincipal principal,
                                @PathVariable @Positive Long shopId) {
        return shopService.suspendShop(principal.id(), shopId);
    }

    @PatchMapping("/{shopId}/reactivate")
    public ShopResponse reactivate(@AuthenticationPrincipal UserPrincipal principal,
                                   @PathVariable @Positive Long shopId) {
        return shopService.reactivateShop(principal.id(), shopId);
    }
}
