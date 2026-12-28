package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.payment.CashfreeWebhookVerifier;
import com.apnidukan.apnidukan.repository.PaymentRepository;
import com.apnidukan.apnidukan.repository.SubscriptionPaymentRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class CashfreeWebhookRouter {
    private final PaymentRepository paymentRepository;
    private final SubscriptionPaymentRepository subscriptionPaymentRepository;
    private final PaymentService paymentService;
    private final SubscriptionService subscriptionService;
    private final ObjectMapper objectMapper;
    private final String webhookSecret;

    public CashfreeWebhookRouter(PaymentRepository paymentRepository,
                                 SubscriptionPaymentRepository subscriptionPaymentRepository,
                                 PaymentService paymentService, SubscriptionService subscriptionService,
                                 ObjectMapper objectMapper,
                                 @Value("${payments.cashfree.webhook-secret:}") String webhookSecret) {
        this.paymentRepository = paymentRepository;
        this.subscriptionPaymentRepository = subscriptionPaymentRepository;
        this.paymentService = paymentService;
        this.subscriptionService = subscriptionService;
        this.objectMapper = objectMapper;
        this.webhookSecret = webhookSecret;
    }

    public void receive(String timestamp, String signature, String rawBody) {
        if (!CashfreeWebhookVerifier.isValid(timestamp, rawBody, signature, webhookSecret)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_WEBHOOK_SIGNATURE",
                    "Cashfree webhook signature is invalid");
        }
        JsonNode root;
        try {
            root = objectMapper.readTree(rawBody);
        } catch (Exception exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_WEBHOOK_PAYLOAD",
                    "Cashfree webhook payload is invalid");
        }
        JsonNode orderId = root.path("data").path("order").get("order_id");
        if (orderId == null || orderId.asText().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_WEBHOOK_PAYLOAD",
                    "Cashfree webhook is missing its order reference");
        }
        String gatewayOrderId = orderId.asText();
        if (subscriptionPaymentRepository.existsByGatewayOrderId(gatewayOrderId)) {
            subscriptionService.acceptCashfreeWebhook(timestamp, signature, rawBody);
        } else if (paymentRepository.existsByGatewayAndGatewayOrderId("CASHFREE", gatewayOrderId)) {
            paymentService.acceptCashfreeWebhook(timestamp, signature, rawBody);
        } else {
            throw new ApiException(HttpStatus.NOT_FOUND, "GATEWAY_ORDER_NOT_FOUND",
                    "Cashfree order reference was not found");
        }
    }
}
