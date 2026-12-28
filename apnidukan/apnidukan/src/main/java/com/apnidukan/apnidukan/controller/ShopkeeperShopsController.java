package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.request.ShopStatusRequest;
import com.apnidukan.apnidukan.dto.request.ShopUpdateRequest;
import com.apnidukan.apnidukan.dto.response.ShopResponse;
import com.apnidukan.apnidukan.dto.response.ShopImageResponse;
import com.apnidukan.apnidukan.security.UserPrincipal;
import com.apnidukan.apnidukan.service.ShopImageService;
import com.apnidukan.apnidukan.service.ShopService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Validated
@PreAuthorize("hasRole('SHOPKEEPER')")
@RequestMapping("/api/v1/shopkeepers/me/shops")
public class ShopkeeperShopsController {
    private final ShopService shopService;
    private final ShopImageService shopImageService;

    public ShopkeeperShopsController(ShopService shopService, ShopImageService shopImageService) {
        this.shopService = shopService;
        this.shopImageService = shopImageService;
    }

    @GetMapping
    public Page<ShopResponse> list(@AuthenticationPrincipal UserPrincipal principal,
                                   @RequestParam(defaultValue = "0") @PositiveOrZero int page,
                                   @RequestParam(defaultValue = "20") @Positive int size) {
        return shopService.getOwnerShops(principal.id(), page, size);
    }

    @GetMapping("/{shopId}")
    public ShopResponse get(@AuthenticationPrincipal UserPrincipal principal,
                            @PathVariable @Positive Long shopId) {
        return shopService.getOwnerShop(principal.id(), shopId);
    }

    @PutMapping("/{shopId}")
    public ShopResponse update(@AuthenticationPrincipal UserPrincipal principal,
                               @PathVariable @Positive Long shopId,
                               @Valid @RequestBody ShopUpdateRequest request) {
        return shopService.updateOwnerShop(principal.id(), shopId, request);
    }

    @PatchMapping("/{shopId}/status")
    public ShopResponse updateStatus(@AuthenticationPrincipal UserPrincipal principal,
                                     @PathVariable @Positive Long shopId,
                                     @Valid @RequestBody ShopStatusRequest request) {
        return shopService.changeOwnerShopStatus(principal.id(), shopId, request.status());
    }

    @PostMapping("/{shopId}/images/{imageType}")
    @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public ShopImageResponse uploadImage(@AuthenticationPrincipal UserPrincipal principal,
                                         @PathVariable @Positive Long shopId,
                                         @PathVariable String imageType,
                                         @RequestPart("file") MultipartFile file) {
        return shopImageService.upload(principal.id(), shopId, imageType, file);
    }

    @DeleteMapping("/{shopId}/images/{imageType}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void deleteImage(@AuthenticationPrincipal UserPrincipal principal,
                            @PathVariable @Positive Long shopId,
                            @PathVariable String imageType) {
        shopImageService.delete(principal.id(), shopId, imageType);
    }
}
