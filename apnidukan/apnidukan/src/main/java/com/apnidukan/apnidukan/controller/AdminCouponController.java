package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.request.AdminCouponRequest;
import com.apnidukan.apnidukan.dto.request.AdminCouponStatusRequest;
import com.apnidukan.apnidukan.dto.response.AdminCouponResponse;
import com.apnidukan.apnidukan.security.UserPrincipal;
import com.apnidukan.apnidukan.service.AdminCouponService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@PreAuthorize("hasRole('ADMIN')")
@RequestMapping("/api/v1/admin/coupons")
public class AdminCouponController {
    private final AdminCouponService couponService;

    public AdminCouponController(AdminCouponService couponService) {
        this.couponService = couponService;
    }

    @GetMapping
    public Page<AdminCouponResponse> list(@RequestParam(defaultValue = "0") @PositiveOrZero int page,
                                          @RequestParam(defaultValue = "20") @Positive int size) {
        return couponService.list(page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminCouponResponse create(@AuthenticationPrincipal UserPrincipal principal,
                                       @Valid @RequestBody AdminCouponRequest request) {
        return couponService.create(principal.id(), request);
    }

    @PutMapping("/{couponId}")
    public AdminCouponResponse update(@AuthenticationPrincipal UserPrincipal principal,
                                      @PathVariable @Positive Long couponId,
                                      @Valid @RequestBody AdminCouponRequest request) {
        return couponService.update(principal.id(), couponId, request);
    }

    @PatchMapping("/{couponId}/status")
    public AdminCouponResponse setStatus(@AuthenticationPrincipal UserPrincipal principal,
                                         @PathVariable @Positive Long couponId,
                                         @Valid @RequestBody AdminCouponStatusRequest request) {
        return couponService.setActive(principal.id(), couponId, request.active());
    }
}
