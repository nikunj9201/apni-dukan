package com.apnidukan.apnidukan.payment;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public interface PaymentGatewayProvider {
    String gatewayName();

    GatewayOrderResponse createOrder(GatewayOrderRequest request);

    List<Map<String, Object>> getOrderPayments(String gatewayOrderId);

    GatewayRefundResponse createRefund(String gatewayOrderId, String refundId,
                                       BigDecimal amount, String reason);
}
