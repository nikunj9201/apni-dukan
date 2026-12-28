package com.apnidukan.apnidukan.payment;

import com.apnidukan.apnidukan.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class CashfreePaymentGatewayProvider implements PaymentGatewayProvider {
    private static final ParameterizedTypeReference<Map<String, Object>> MAP_TYPE =
            new ParameterizedTypeReference<>() { };
    private final RestClient restClient;
    private final String clientId;
    private final String clientSecret;
    private final String apiVersion;
    private final boolean enabled;
    private final boolean easySplitEnabled;
    private final String easySplitApprovalReference;

    public CashfreePaymentGatewayProvider(
            RestClient.Builder builder,
            @Value("${payments.cashfree.base-url:https://sandbox.cashfree.com/pg}") String baseUrl,
            @Value("${payments.cashfree.client-id:}") String clientId,
            @Value("${payments.cashfree.client-secret:}") String clientSecret,
            @Value("${payments.cashfree.api-version:2025-01-01}") String apiVersion,
            @Value("${payments.cashfree.enabled:false}") boolean enabled,
            @Value("${payments.cashfree.easy-split-enabled:false}") boolean easySplitEnabled,
            @Value("${payments.cashfree.easy-split-approval-reference:}") String easySplitApprovalReference) {
        this.restClient = builder.baseUrl(baseUrl).build();
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.apiVersion = apiVersion;
        this.enabled = enabled;
        this.easySplitEnabled = easySplitEnabled;
        this.easySplitApprovalReference = easySplitApprovalReference;
    }

    @Override
    public String gatewayName() {
        return "CASHFREE";
    }

    @Override
    public GatewayOrderResponse createOrder(GatewayOrderRequest request) {
        requireEnabled();
        Map<String, Object> customer = new LinkedHashMap<>();
        customer.put("customer_id", request.customerId());
        customer.put("customer_name", request.customerName());
        customer.put("customer_email", request.customerEmail());
        customer.put("customer_phone", request.customerPhone());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("order_id", request.orderId());
        body.put("order_amount", request.amount());
        body.put("order_currency", request.currency());
        body.put("customer_details", customer);
        body.put("order_note", "Apni Dukan order " + request.orderId());
        if (isEasySplitEnabled() && request.vendorId() != null && request.vendorAmount() != null) {
            body.put("order_splits", List.of(Map.of(
                    "vendor_id", request.vendorId(),
                    "amount", request.vendorAmount())));
        }
        Map<String, Object> response = call(() -> restClient.post()
                .uri("/orders")
                .headers(headers -> {
                    headers.set("x-api-version", apiVersion);
                    headers.set("x-client-id", clientId);
                    headers.set("x-client-secret", clientSecret);
                    headers.set("x-idempotency-key", request.idempotencyKey());
                })
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(MAP_TYPE));
        String gatewayOrderId = stringValue(response, "order_id");
        String sessionId = stringValue(response, "payment_session_id");
        if (gatewayOrderId == null || sessionId == null) {
            throw gatewayFailure("Cashfree returned an incomplete payment session");
        }
        return new GatewayOrderResponse(gatewayOrderId, sessionId);
    }

    @Override
    public List<Map<String, Object>> getOrderPayments(String gatewayOrderId) {
        requireEnabled();
        List<Map<String, Object>> result = call(() -> restClient.get()
                .uri("/orders/{orderId}/payments", gatewayOrderId)
                .headers(this::setCredentials)
                .retrieve()
                .body(new ParameterizedTypeReference<>() { }));
        return result == null ? List.of() : result;
    }

    @Override
    public GatewayRefundResponse createRefund(String gatewayOrderId, String refundId,
                                              BigDecimal amount, String reason) {
        requireEnabled();
        Map<String, Object> response = call(() -> restClient.post()
                .uri("/orders/{orderId}/refunds", gatewayOrderId)
                .headers(headers -> {
                    setCredentials(headers);
                    headers.set("x-idempotency-key", refundId);
                })
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("refund_amount", amount, "refund_id", refundId,
                        "refund_note", reason == null ? "Apni Dukan refund" : reason))
                .retrieve()
                .body(MAP_TYPE));
        if (response == null) {
            throw gatewayFailure("Cashfree returned an empty refund response");
        }
        return new GatewayRefundResponse(stringValue(response, "refund_id"),
                stringValue(response, "refund_status"));
    }

    public boolean isEnabled() {
        return enabled && !clientId.isBlank() && !clientSecret.isBlank();
    }

    public boolean isEasySplitEnabled() {
        return easySplitEnabled && !easySplitApprovalReference.isBlank();
    }

    private void setCredentials(org.springframework.http.HttpHeaders headers) {
        headers.set("x-api-version", apiVersion);
        headers.set("x-client-id", clientId);
        headers.set("x-client-secret", clientSecret);
    }

    private void requireEnabled() {
        if (!isEnabled()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PAYMENT_GATEWAY_DISABLED",
                    "Online payments are not enabled for this environment");
        }
    }

    private <T> T call(java.util.function.Supplier<T> action) {
        try {
            return action.get();
        } catch (org.springframework.web.client.RestClientException exception) {
            throw gatewayFailure("Cashfree payment service request failed");
        }
    }

    private String stringValue(Map<String, Object> response, String key) {
        Object value = response == null ? null : response.get(key);
        return value == null ? null : value.toString();
    }

    private ApiException gatewayFailure(String message) {
        return new ApiException(HttpStatus.BAD_GATEWAY, "PAYMENT_GATEWAY_ERROR", message);
    }
}
