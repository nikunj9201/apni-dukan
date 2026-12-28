package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.request.SubscriptionPurchaseRequest;
import com.apnidukan.apnidukan.dto.response.SubscriptionHistoryResponse;
import com.apnidukan.apnidukan.dto.response.SubscriptionPaymentResponse;
import com.apnidukan.apnidukan.dto.response.SubscriptionPlanResponse;
import com.apnidukan.apnidukan.dto.response.SubscriptionResponse;
import com.apnidukan.apnidukan.security.UserPrincipal;
import com.apnidukan.apnidukan.service.SubscriptionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Validated
@PreAuthorize("hasRole('SHOPKEEPER')")
@RequestMapping("/api/v1/shopkeepers/me")
public class ShopkeeperSubscriptionController {
    private final SubscriptionService subscriptionService;

    public ShopkeeperSubscriptionController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @GetMapping("/subscription-plans")
    public List<SubscriptionPlanResponse> availablePlans() {
        return subscriptionService.availablePlans();
    }

    @PostMapping("/subscriptions")
    public SubscriptionPaymentResponse purchase(@AuthenticationPrincipal UserPrincipal principal,
                                                @Valid @RequestBody SubscriptionPurchaseRequest request) {
        return subscriptionService.purchase(principal.id(), request.planId());
    }

    @GetMapping("/subscriptions/current")
    public SubscriptionResponse current(@AuthenticationPrincipal UserPrincipal principal) {
        return subscriptionService.current(principal.id());
    }

    @GetMapping("/subscriptions")
    public List<SubscriptionResponse> history(@AuthenticationPrincipal UserPrincipal principal) {
        return subscriptionService.history(principal.id());
    }

    @GetMapping("/subscriptions/{subscriptionId}/history")
    public List<SubscriptionHistoryResponse> subscriptionHistory(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long subscriptionId) {
        return subscriptionService.history(principal.id(), subscriptionId);
    }
}
