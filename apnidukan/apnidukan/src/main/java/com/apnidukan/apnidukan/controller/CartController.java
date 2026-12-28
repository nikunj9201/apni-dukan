package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.request.CartItemRequest;
import com.apnidukan.apnidukan.dto.request.CartQuantityRequest;
import com.apnidukan.apnidukan.dto.response.CartResponse;
import com.apnidukan.apnidukan.security.UserPrincipal;
import com.apnidukan.apnidukan.service.CartService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@PreAuthorize("hasRole('CUSTOMER')")
@RequestMapping("/api/v1/customer/me/cart")
public class CartController {
    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public CartResponse getCart(@AuthenticationPrincipal UserPrincipal principal) {
        return cartService.getCart(principal.id());
    }

    @PostMapping("/items")
    public CartResponse addItem(@AuthenticationPrincipal UserPrincipal principal,
                                @Valid @RequestBody CartItemRequest request) {
        return cartService.addItem(principal.id(), request);
    }

    @PutMapping("/items/{itemId}")
    public CartResponse updateItem(@AuthenticationPrincipal UserPrincipal principal,
                                   @PathVariable @Positive Long itemId,
                                   @Valid @RequestBody CartQuantityRequest request) {
        return cartService.updateItem(principal.id(), itemId, request);
    }

    @DeleteMapping("/items/{itemId}")
    public CartResponse removeItem(@AuthenticationPrincipal UserPrincipal principal,
                                   @PathVariable @Positive Long itemId) {
        return cartService.removeItem(principal.id(), itemId);
    }

    @DeleteMapping
    public CartResponse clear(@AuthenticationPrincipal UserPrincipal principal) {
        return cartService.clear(principal.id());
    }
}
