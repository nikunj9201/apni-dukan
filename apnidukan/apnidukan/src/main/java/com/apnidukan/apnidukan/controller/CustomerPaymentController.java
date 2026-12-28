package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.response.PaymentResponse;
import com.apnidukan.apnidukan.dto.response.PaymentSessionResponse;
import com.apnidukan.apnidukan.security.UserPrincipal;
import com.apnidukan.apnidukan.service.PaymentService;
import jakarta.validation.constraints.Positive;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@PreAuthorize("hasRole('CUSTOMER')")
@RequestMapping("/api/v1/customer/me/orders/{orderId}/payment")
public class CustomerPaymentController {
    private final PaymentService paymentService;

    public CustomerPaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/session")
    public PaymentSessionResponse createSession(@AuthenticationPrincipal UserPrincipal principal,
                                                @PathVariable @Positive Long orderId) {
        return paymentService.createPaymentSession(principal.id(), orderId);
    }

    @GetMapping
    public PaymentResponse payment(@AuthenticationPrincipal UserPrincipal principal,
                                   @PathVariable @Positive Long orderId) {
        return paymentService.customerPayment(principal.id(), orderId);
    }
}
