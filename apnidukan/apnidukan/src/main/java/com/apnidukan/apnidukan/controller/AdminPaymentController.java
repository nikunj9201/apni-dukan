package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.request.CashfreeVendorMappingRequest;
import com.apnidukan.apnidukan.dto.request.RefundRequest;
import com.apnidukan.apnidukan.dto.response.PaymentResponse;
import com.apnidukan.apnidukan.service.PaymentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@PreAuthorize("hasRole('ADMIN')")
@RequestMapping("/api/v1/admin")
public class AdminPaymentController {
    private final PaymentService paymentService;

    public AdminPaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/payments/{paymentId}/refunds")
    public PaymentResponse refund(@PathVariable @Positive Long paymentId,
                                  @Valid @RequestBody RefundRequest request) {
        return paymentService.refund(paymentId, request.amount(), request.reason());
    }

    @PostMapping("/payments/{paymentId}/reconcile")
    public PaymentResponse reconcile(@PathVariable @Positive Long paymentId) {
        return paymentService.reconcile(paymentId);
    }

    @PostMapping("/shopkeepers/{shopkeeperId}/cashfree-vendor")
    public void mapCashfreeVendor(@PathVariable @Positive Long shopkeeperId,
                                  @Valid @RequestBody CashfreeVendorMappingRequest request) {
        paymentService.mapCashfreeVendor(shopkeeperId, request);
    }
}
