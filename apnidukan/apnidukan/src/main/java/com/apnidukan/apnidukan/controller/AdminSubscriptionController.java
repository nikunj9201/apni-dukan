package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.request.SubscriptionPlanRequest;
import com.apnidukan.apnidukan.dto.request.SubscriptionPlanStatusRequest;
import com.apnidukan.apnidukan.dto.response.SubscriptionPlanResponse;
import com.apnidukan.apnidukan.dto.response.SubscriptionResponse;
import com.apnidukan.apnidukan.service.SubscriptionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@PreAuthorize("hasRole('ADMIN')")
@RequestMapping("/api/v1/admin")
public class AdminSubscriptionController {
    private final SubscriptionService subscriptionService;

    public AdminSubscriptionController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @PostMapping("/subscription-plans")
    public SubscriptionPlanResponse createPlan(@Valid @RequestBody SubscriptionPlanRequest request) {
        return subscriptionService.createPlan(request);
    }

    @PutMapping("/subscription-plans/{planId}")
    public SubscriptionPlanResponse updatePlan(@PathVariable @Positive Long planId,
                                               @Valid @RequestBody SubscriptionPlanRequest request) {
        return subscriptionService.updatePlan(planId, request);
    }

    @PatchMapping("/subscription-plans/{planId}/status")
    public SubscriptionPlanResponse setPlanStatus(@PathVariable @Positive Long planId,
                                                  @Valid @RequestBody SubscriptionPlanStatusRequest request) {
        return subscriptionService.setPlanActive(planId, request.active());
    }

    @GetMapping("/subscriptions")
    public Page<SubscriptionResponse> report(@RequestParam(defaultValue = "0") @PositiveOrZero int page,
                                             @RequestParam(defaultValue = "20") @Positive int size) {
        return subscriptionService.report(page, size);
    }
}
