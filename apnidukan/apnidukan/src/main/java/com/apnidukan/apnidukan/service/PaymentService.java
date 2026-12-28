package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.dto.request.RefundRequest;
import com.apnidukan.apnidukan.dto.request.CashfreeVendorMappingRequest;
import com.apnidukan.apnidukan.dto.response.PaymentResponse;
import com.apnidukan.apnidukan.dto.response.PaymentSessionResponse;
import com.apnidukan.apnidukan.dto.response.PaymentTransactionResponse;
import com.apnidukan.apnidukan.entity.Order;
import com.apnidukan.apnidukan.entity.OrderItem;
import com.apnidukan.apnidukan.entity.OrderStatusHistory;
import com.apnidukan.apnidukan.entity.Payment;
import com.apnidukan.apnidukan.entity.PaymentSettlement;
import com.apnidukan.apnidukan.entity.PaymentTransaction;
import com.apnidukan.apnidukan.entity.PlatformCommission;
import com.apnidukan.apnidukan.entity.User;
import com.apnidukan.apnidukan.enums.OrderStatus;
import com.apnidukan.apnidukan.enums.PaymentMethod;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.payment.CashfreePaymentGatewayProvider;
import com.apnidukan.apnidukan.payment.CashfreeWebhookVerifier;
import com.apnidukan.apnidukan.payment.GatewayOrderRequest;
import com.apnidukan.apnidukan.payment.GatewayOrderResponse;
import com.apnidukan.apnidukan.payment.GatewayRefundResponse;
import com.apnidukan.apnidukan.repository.OrderItemRepository;
import com.apnidukan.apnidukan.repository.OrderStatusHistoryRepository;
import com.apnidukan.apnidukan.repository.PaymentRepository;
import com.apnidukan.apnidukan.repository.PaymentSettlementRepository;
import com.apnidukan.apnidukan.repository.PaymentTransactionRepository;
import com.apnidukan.apnidukan.repository.PaymentWebhookEventRepository;
import com.apnidukan.apnidukan.repository.PlatformCommissionRepository;
import com.apnidukan.apnidukan.repository.ShopkeeperRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PaymentService {
    private static final BigDecimal COMMISSION_RATE = new BigDecimal("0.0500");
    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final PaymentRepository paymentRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final PaymentSettlementRepository settlementRepository;
    private final PlatformCommissionRepository commissionRepository;
    private final PaymentWebhookEventRepository webhookRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final ShopkeeperRepository shopkeeperRepository;
    private final CashfreePaymentGatewayProvider cashfree;
    private final InventoryService inventoryService;
    private final ObjectMapper objectMapper;
    private final String webhookSecret;
    private final boolean cashOnDeliveryEnabled;

    public PaymentService(PaymentRepository paymentRepository,
                          PaymentTransactionRepository transactionRepository,
                          PaymentSettlementRepository settlementRepository,
                          PlatformCommissionRepository commissionRepository,
                          PaymentWebhookEventRepository webhookRepository,
                          OrderItemRepository orderItemRepository,
                          OrderStatusHistoryRepository historyRepository,
                          ShopkeeperRepository shopkeeperRepository,
                          CashfreePaymentGatewayProvider cashfree,
                          InventoryService inventoryService,
                          ObjectMapper objectMapper,
                          @Value("${payments.cashfree.webhook-secret:}") String webhookSecret,
                          @Value("${payments.cash-on-delivery.enabled:true}") boolean cashOnDeliveryEnabled) {
        this.paymentRepository = paymentRepository;
        this.transactionRepository = transactionRepository;
        this.settlementRepository = settlementRepository;
        this.commissionRepository = commissionRepository;
        this.webhookRepository = webhookRepository;
        this.orderItemRepository = orderItemRepository;
        this.historyRepository = historyRepository;
        this.shopkeeperRepository = shopkeeperRepository;
        this.cashfree = cashfree;
        this.inventoryService = inventoryService;
        this.objectMapper = objectMapper;
        this.webhookSecret = webhookSecret;
        this.cashOnDeliveryEnabled = cashOnDeliveryEnabled;
    }

    @Transactional
    public void initializeForOrder(Order order, PaymentMethod method) {
        if (method == PaymentMethod.CASH_ON_DELIVERY && !cashOnDeliveryEnabled) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PAYMENT_METHOD_DISABLED",
                    "Cash on Delivery is not enabled");
        }
        if (method == PaymentMethod.ONLINE && !cashfree.isEnabled()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PAYMENT_GATEWAY_DISABLED",
                    "Online payments are not enabled for this environment");
        }
        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setGateway(method == PaymentMethod.CASH_ON_DELIVERY
                ? "CASH_ON_DELIVERY" : cashfree.gatewayName());
        payment.setAmount(order.getTotalAmount());
        payment.setCurrency("INR");
        payment.setGatewayChargeAmount(ZERO);
        payment.setRefundAmount(ZERO);
        payment.setShopkeeperPayableAmount(ZERO);
        payment.setPaymentStatus("CREATED");
        payment.setIdempotencyKey("order-payment-" + order.getOrderNumber());
        payment = paymentRepository.saveAndFlush(payment);
        saveTransaction(payment, "CREATE", "CREATED", order.getTotalAmount(),
                null, order.getOrderNumber(), null);
    }

    @Transactional
    public PaymentSessionResponse createPaymentSession(Long customerUserId, Long orderId) {
        Payment payment = paymentRepository.findLockedByOrderId(orderId)
                .orElseThrow(this::paymentNotFound);
        Order order = payment.getOrder();
        if (!order.getCustomer().getUser().getId().equals(customerUserId)) {
            throw paymentNotFound();
        }
        if (!"CASHFREE".equals(payment.getGateway())) {
            throw new ApiException(HttpStatus.CONFLICT, "ONLINE_PAYMENT_NOT_REQUIRED",
                    "This order is not configured for online payment");
        }
        if (payment.getPaymentSessionId() != null
                && ("PENDING".equals(payment.getPaymentStatus()) || "CREATED".equals(payment.getPaymentStatus()))) {
            return sessionResponse(payment);
        }
        if (!OrderStatus.PENDING_PAYMENT.name().equals(order.getOrderStatus())
                || "CAPTURED".equals(payment.getPaymentStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_NOT_AVAILABLE",
                    "This order is not available for online payment");
        }
        if (!cashfree.isEnabled()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PAYMENT_GATEWAY_DISABLED",
                    "Online payments are not enabled for this environment");
        }
        User customer = order.getCustomer().getUser();
        if (customer.getMobileNumber() == null || customer.getMobileNumber().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CUSTOMER_PHONE_REQUIRED",
                    "A verified mobile number is required to start online payment");
        }
        BigDecimal eligibleAmount = eligibleAmount(order);
        BigDecimal commission = commissionFor(eligibleAmount);
        String vendorId = null;
        BigDecimal vendorAmount = null;
        if (cashfree.isEasySplitEnabled()) {
            vendorId = order.getShop().getShopkeeper().getCashfreeVendorId();
            if (vendorId == null || !"ACTIVE".equals(order.getShop().getShopkeeper().getCashfreeVendorStatus())) {
                throw new ApiException(HttpStatus.CONFLICT, "SHOPKEEPER_GATEWAY_ONBOARDING_REQUIRED",
                        "This shopkeeper is not enabled as a Cashfree Easy Split vendor");
            }
            vendorAmount = payment.getAmount().subtract(commission).max(ZERO);
        }
        GatewayOrderResponse gatewayOrder = cashfree.createOrder(new GatewayOrderRequest(
                order.getOrderNumber(), payment.getAmount(), payment.getCurrency(),
                String.valueOf(order.getCustomer().getId()), customer.getFullName(),
                customer.getEmail(), customer.getMobileNumber(), vendorId, vendorAmount,
                payment.getIdempotencyKey()));
        payment.setGatewayOrderId(gatewayOrder.gatewayOrderId());
        payment.setPaymentSessionId(gatewayOrder.paymentSessionId());
        payment.setPaymentStatus("PENDING");
        saveTransaction(payment, "CREATE", "SUCCESS", payment.getAmount(),
                gatewayOrder.gatewayOrderId(), order.getOrderNumber(), null);
        return sessionResponse(payment);
    }

    @Transactional(readOnly = true)
    public PaymentResponse customerPayment(Long customerUserId, Long orderId) {
        Payment payment = paymentRepository.findByOrder_IdAndOrder_Customer_User_Id(orderId, customerUserId)
                .orElseThrow(this::paymentNotFound);
        return response(payment);
    }

    @Transactional
    public void acceptCashfreeWebhook(String timestamp, String signature, String rawBody) {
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
        String type = text(root, "type");
        JsonNode data = root.path("data");
        JsonNode orderNode = data.path("order");
        JsonNode paymentNode = data.path("payment");
        JsonNode refundNode = data.path("refund");
        String gatewayOrderId = text(orderNode, "order_id");
        if (gatewayOrderId == null || gatewayOrderId.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_WEBHOOK_PAYLOAD",
                    "Cashfree webhook is missing its order reference");
        }
        Payment payment = paymentRepository.findByGatewayAndGatewayOrderId("CASHFREE", gatewayOrderId)
                .orElseThrow(this::paymentNotFound);
        if (paymentNode.isObject()) {
            handlePaymentWebhook(type, payment, paymentNode);
        } else if (refundNode.isObject()) {
            handleRefundWebhook(type, payment, refundNode);
        } else {
            throw new ApiException(HttpStatus.BAD_REQUEST, "UNSUPPORTED_WEBHOOK_EVENT",
                    "Cashfree webhook event is not a supported payment or refund event");
        }
    }

    @Transactional
    public PaymentResponse refund(Long paymentId, BigDecimal amount, String reason) {
        if (amount == null || amount.signum() <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REFUND_AMOUNT",
                    "Refund amount must be greater than zero");
        }
        Payment payment = paymentRepository.findLockedById(paymentId).orElseThrow(this::paymentNotFound);
        if (!"CASHFREE".equals(payment.getGateway())
                || !("CAPTURED".equals(payment.getPaymentStatus())
                || "PARTIALLY_REFUNDED".equals(payment.getPaymentStatus())
                || "LATE_CAPTURE_REVIEW".equals(payment.getPaymentStatus()))) {
            throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_NOT_REFUNDABLE",
                    "Only captured Cashfree payments can be refunded");
        }
        BigDecimal remaining = payment.getAmount().subtract(payment.getRefundAmount());
        if (amount.compareTo(remaining) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "REFUND_EXCEEDS_PAYMENT",
                    "Refund amount exceeds the remaining captured amount");
        }
        String refundId = "rf_" + UUID.randomUUID().toString().replace("-", "");
        PaymentTransaction transaction = saveTransaction(payment, "REFUND", "PENDING", amount,
                null, refundId, reason);
        GatewayRefundResponse result = cashfree.createRefund(payment.getGatewayOrderId(), refundId, amount, reason);
        transaction.setGatewayReference(result.refundId() == null ? refundId : result.refundId());
        transaction.setTransactionStatus(normalizeRefundStatus(result.refundStatus()));
        transactionRepository.save(transaction);
        if ("SUCCESS".equals(transaction.getTransactionStatus())) {
            applyRefund(payment, transaction, amount);
        } else if ("PENDING".equals(transaction.getTransactionStatus())) {
            payment.setPaymentStatus("REFUND_PENDING");
        }
        return response(payment);
    }

    @Transactional
    public PaymentResponse reconcile(Long paymentId) {
        Payment payment = paymentRepository.findLockedById(paymentId).orElseThrow(this::paymentNotFound);
        if (!"CASHFREE".equals(payment.getGateway()) || payment.getGatewayOrderId() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_NOT_RECONCILABLE",
                    "This payment has no Cashfree order to reconcile");
        }
        List<Map<String, Object>> statuses = cashfree.getOrderPayments(payment.getGatewayOrderId());
        Map<String, Object> status = statuses.stream()
                .filter(row -> "SUCCESS".equalsIgnoreCase(String.valueOf(row.get("payment_status"))))
                .max(Comparator.comparing(row -> String.valueOf(row.get("payment_time"))))
                .orElseGet(() -> statuses.stream().max(Comparator.comparing(
                        row -> String.valueOf(row.get("payment_time")))).orElse(null));
        if (status != null) {
            String paymentStatus = string(status.get("payment_status"));
            String gatewayTransactionId = string(status.get("cf_payment_id"));
            BigDecimal amount = decimal(status.get("payment_amount"));
            if ("SUCCESS".equalsIgnoreCase(paymentStatus)) {
                applyCapturedPayment(payment, gatewayTransactionId, amount, null);
            } else if ("FAILED".equalsIgnoreCase(paymentStatus) || "USER_DROPPED".equalsIgnoreCase(paymentStatus)) {
                applyFailedPayment(payment, gatewayTransactionId, amount, paymentStatus);
            }
        }
        return response(payment);
    }

    @Transactional
    public PaymentResponse markCashOnDeliveryCollected(Long shopkeeperUserId, Long orderId) {
        Payment payment = paymentRepository.findLockedByOrderId(orderId).orElseThrow(this::paymentNotFound);
        if (!"CASH_ON_DELIVERY".equals(payment.getGateway())
                || !payment.getOrder().getShop().getShopkeeper().getUser().getId().equals(shopkeeperUserId)) {
            throw paymentNotFound();
        }
        if ("CAPTURED".equals(payment.getPaymentStatus())) {
            return response(payment);
        }

        if (!"DELIVERED".equals(payment.getOrder().getOrderStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "ORDER_NOT_DELIVERED",
                    "Cash on Delivery can be collected only after the order is delivered");
        }
        payment.setPaymentStatus("CAPTURED");
        payment.getOrder().setPaymentStatus("PAID");
        saveTransaction(payment, "COD_COLLECTION", "SUCCESS", payment.getAmount(),
                null, "COD order " + orderId, null);
        recordCodCommission(payment);
        return response(payment);
    }

    @Transactional
    public void mapCashfreeVendor(Long shopkeeperId, CashfreeVendorMappingRequest request) {
        var shopkeeper = shopkeeperRepository.findById(shopkeeperId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SHOPKEEPER_NOT_FOUND",
                        "Shopkeeper not found"));
        shopkeeper.setCashfreeVendorId(request.vendorId().trim());
        shopkeeper.setCashfreeVendorStatus(request.status());
        shopkeeperRepository.save(shopkeeper);
    }

    @Transactional
    public void cancelUncapturedPayment(Long orderId, String reason) {
        paymentRepository.findLockedByOrderId(orderId).ifPresent(payment -> {
            if ("CREATED".equals(payment.getPaymentStatus()) || "PENDING".equals(payment.getPaymentStatus())) {
                payment.setPaymentStatus("CANCELLED");
                saveTransaction(payment, "CANCEL", "SUCCESS", ZERO,
                        null, "Order " + orderId, reason);
            }
        });
    }

    private void handlePaymentWebhook(String type, Payment payment, JsonNode paymentNode) {
        String gatewayTransactionId = text(paymentNode, "cf_payment_id");
        String status = text(paymentNode, "payment_status");
        String eventId = "payment-" + (gatewayTransactionId == null ? "unknown" : gatewayTransactionId)
                + "-" + (status == null ? "unknown" : status);
        if (!webhookRepository.claimCashfreeEvent(eventId, type, payment.getId())) {
            return;
        }
        var event = webhookRepository.findCashfreeEvent(eventId).orElseThrow();
        BigDecimal amount = decimal(paymentNode.path("payment_amount"));
        BigDecimal charge = decimal(paymentNode.path("payment_surcharge")
                .path("payment_surcharge_service_charge"));
        if ("SUCCESS".equalsIgnoreCase(status)) {
            applyCapturedPayment(payment, gatewayTransactionId, amount, charge);
            webhookRepository.markProcessed(eventId, event, "PROCESSED", payment.getId());
        } else if ("FAILED".equalsIgnoreCase(status) || "USER_DROPPED".equalsIgnoreCase(status)) {
            applyFailedPayment(payment, gatewayTransactionId, amount, status);
            webhookRepository.markProcessed(eventId, event, "PROCESSED", payment.getId());
        } else {
            webhookRepository.markProcessed(eventId, event, "IGNORED", payment.getId());
        }
    }

    private void handleRefundWebhook(String type, Payment payment, JsonNode refundNode) {
        String refundId = text(refundNode, "refund_id");
        String status = text(refundNode, "refund_status");
        if (refundId == null || status == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_WEBHOOK_PAYLOAD",
                    "Cashfree refund webhook is missing the refund reference");
        }
        String eventId = "refund-" + refundId + "-" + status;
        if (!webhookRepository.claimCashfreeEvent(eventId, type, payment.getId())) {
            return;
        }
        var event = webhookRepository.findCashfreeEvent(eventId).orElseThrow();
        PaymentTransaction transaction = transactionRepository
                .findByPayment_IdAndTransactionTypeAndGatewayReference(payment.getId(), "REFUND", refundId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REFUND_NOT_FOUND",
                        "Refund record not found"));
        transaction.setTransactionStatus(normalizeRefundStatus(status));
        if ("SUCCESS".equals(transaction.getTransactionStatus())) {
            applyRefund(payment, transaction, decimal(refundNode.path("refund_amount")));
        }
        webhookRepository.markProcessed(eventId, event, "PROCESSED", payment.getId());
    }

    private void applyCapturedPayment(Payment payment, String gatewayTransactionId,
                                      BigDecimal amount, BigDecimal gatewayCharge) {
        if (gatewayTransactionId == null || amount == null || amount.compareTo(payment.getAmount()) != 0) {
            throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_AMOUNT_MISMATCH",
                    "Cashfree payment amount or reference does not match the order");
        }
        if ("CAPTURED".equals(payment.getPaymentStatus())) {
            if (!transactionRepository.existsByPayment_IdAndGatewayTransactionId(
                    payment.getId(), gatewayTransactionId)) {
                saveTransaction(payment, "DUPLICATE_CAPTURE", "REVIEW_REQUIRED", amount,
                        gatewayTransactionId, "Additional successful gateway payment requires reconciliation", null);
            }
            return;
        }
        if ("FAILED".equals(payment.getPaymentStatus()) || "CANCELLED".equals(payment.getPaymentStatus())
                || OrderStatus.CANCELLED.name().equals(payment.getOrder().getOrderStatus())) {
            payment.setPaymentStatus("LATE_CAPTURE_REVIEW");
            payment.getOrder().setPaymentStatus("PAID_AFTER_CANCEL");
            payment.setShopkeeperPayableAmount(ZERO);
            saveTransaction(payment, "CAPTURE", "REVIEW_REQUIRED", amount, gatewayTransactionId,
                    "Verified capture received after order cancellation; manual refund review required", null);
            return;
        }
        if (!"PENDING".equals(payment.getPaymentStatus()) && !"CREATED".equals(payment.getPaymentStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_NOT_CAPTURABLE",
                    "Payment is not in a capturable state");
        }
        payment.setPaymentStatus("CAPTURED");
        payment.getOrder().setPaymentStatus("PAID");
        if (gatewayCharge != null && gatewayCharge.signum() >= 0) {
            payment.setGatewayChargeAmount(gatewayCharge.setScale(2, RoundingMode.HALF_UP));
        }
        saveTransaction(payment, "CAPTURE", "SUCCESS", amount, gatewayTransactionId,
                "Cashfree payment captured", null);
        if (OrderStatus.PENDING_PAYMENT.name().equals(payment.getOrder().getOrderStatus())) {
            Order order = payment.getOrder();
            order.setOrderStatus(OrderStatus.PENDING.name());
            saveStatusHistory(order, OrderStatus.PENDING_PAYMENT, OrderStatus.PENDING, null,
                    "Online payment verified by Cashfree");
        }
        recordCommissionAndPayable(payment, payment.getGatewayChargeAmount());
    }

    private void applyFailedPayment(Payment payment, String gatewayTransactionId,
                                    BigDecimal amount, String gatewayStatus) {
        if (amount != null && amount.compareTo(payment.getAmount()) != 0) {
            throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_AMOUNT_MISMATCH",
                    "Cashfree payment amount does not match the order");
        }
        if ("CAPTURED".equals(payment.getPaymentStatus()) || "FAILED".equals(payment.getPaymentStatus())) {
            return;
        }
        payment.setPaymentStatus("FAILED");
        payment.getOrder().setPaymentStatus("FAILED");
        saveTransaction(payment, "PAYMENT", "FAILED", amount == null ? payment.getAmount() : amount,
                gatewayTransactionId, "Cashfree status: " + gatewayStatus, null);
        if (OrderStatus.PENDING_PAYMENT.name().equals(payment.getOrder().getOrderStatus())) {
            Order order = payment.getOrder();
            restoreOrderStock(order.getId());
            order.setOrderStatus(OrderStatus.CANCELLED.name());
            saveStatusHistory(order, OrderStatus.PENDING_PAYMENT, OrderStatus.CANCELLED,
                    null, "Online payment failed");
        }
    }

    private void applyRefund(Payment payment, PaymentTransaction transaction, BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_GATEWAY_REFUND",
                    "Cashfree returned an invalid refund amount");
        }
        if (transaction.getTransactionStatus().equals("REFUNDED")) {
            return;
        }
        BigDecimal nextRefundTotal = payment.getRefundAmount().add(amount);
        if (nextRefundTotal.compareTo(payment.getAmount()) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "REFUND_EXCEEDS_PAYMENT",
                    "Cashfree refund total exceeds the captured amount");
        }
        transaction.setTransactionStatus("REFUNDED");
        transactionRepository.save(transaction);
        payment.setRefundAmount(nextRefundTotal);
        payment.setPaymentStatus(nextRefundTotal.compareTo(payment.getAmount()) == 0
                ? "REFUNDED" : "PARTIALLY_REFUNDED");
        payment.getOrder().setPaymentStatus(payment.getPaymentStatus());
        updateCommissionAndPayable(payment);
    }

    private void recordCommissionAndPayable(Payment payment, BigDecimal gatewayCharge) {
        Order order = payment.getOrder();
        BigDecimal eligible = eligibleAmount(order);
        BigDecimal commissionAmount = commissionFor(eligible);
        PlatformCommission commission = commissionRepository.findByPayment_Id(payment.getId())
                .orElseGet(PlatformCommission::new);
        commission.setPayment(payment);
        commission.setOrder(order);
        commission.setCommissionRate(COMMISSION_RATE);
        commission.setEligibleAmount(eligible);
        commission.setCommissionAmount(commissionAmount);
        commission.setCommissionStatus("EARNED");
        commissionRepository.save(commission);
        order.setPlatformCommission(commissionAmount);
        payment.setShopkeeperPayableAmount(eligible.subtract(commissionAmount)
                .subtract(gatewayCharge).subtract(payment.getRefundAmount()).max(ZERO));
        createPendingSettlement(payment, eligible, commissionAmount);
    }

    private void recordCodCommission(Payment payment) {
        Order order = payment.getOrder();
        BigDecimal eligible = eligibleAmount(order);
        BigDecimal commissionAmount = commissionFor(eligible);
        PlatformCommission commission = commissionRepository.findByPayment_Id(payment.getId())
                .orElseGet(PlatformCommission::new);
        commission.setPayment(payment);
        commission.setOrder(order);
        commission.setCommissionRate(COMMISSION_RATE);
        commission.setEligibleAmount(eligible);
        commission.setCommissionAmount(commissionAmount);
        commission.setCommissionStatus("EARNED");
        commissionRepository.save(commission);
        order.setPlatformCommission(commissionAmount);
        payment.setShopkeeperPayableAmount(ZERO);
        PaymentSettlement settlement = settlementRepository.findByPayment_Id(payment.getId())
                .orElseGet(PaymentSettlement::new);
        settlement.setPayment(payment);
        settlement.setShopkeeper(order.getShop().getShopkeeper());
        settlement.setGrossAmount(eligible);
        settlement.setCommissionAmount(commissionAmount);
        settlement.setNetAmount(ZERO);
        settlement.setSettlementStatus("COD_COMMISSION_DUE");
        settlement.setIdempotencyKey("payment-settlement-" + payment.getId());
        settlementRepository.save(settlement);
    }

    private void updateCommissionAndPayable(Payment payment) {
        if (OrderStatus.CANCELLED.name().equals(payment.getOrder().getOrderStatus())) {
            commissionRepository.findByPayment_Id(payment.getId()).ifPresent(commission -> {
                commission.setCommissionAmount(ZERO);
                commission.setCommissionStatus("REVERSED");
            });
            payment.getOrder().setPlatformCommission(ZERO);
            payment.setShopkeeperPayableAmount(ZERO);
            return;
        }
        BigDecimal originalEligible = eligibleAmount(payment.getOrder());
        BigDecimal netEligible = originalEligible.subtract(payment.getRefundAmount()).max(ZERO);
        BigDecimal commissionAmount = commissionFor(netEligible);
        commissionRepository.findByPayment_Id(payment.getId()).ifPresent(commission -> {
            commission.setEligibleAmount(netEligible);
            commission.setCommissionAmount(commissionAmount);
            commission.setCommissionStatus(netEligible.signum() == 0 ? "REVERSED" : "ADJUSTED");
        });
        payment.getOrder().setPlatformCommission(commissionAmount);
        payment.setShopkeeperPayableAmount(netEligible.subtract(commissionAmount)
                .subtract(payment.getGatewayChargeAmount()).max(ZERO));
        settlementRepository.findByPayment_Id(payment.getId()).ifPresent(settlement -> {
            settlement.setGrossAmount(netEligible);
            settlement.setCommissionAmount(commissionAmount);
            settlement.setNetAmount(payment.getShopkeeperPayableAmount());
            if ("SETTLED".equals(settlement.getSettlementStatus())) {
                settlement.setSettlementStatus("ADJUSTMENT_REQUIRED");
            }
        });
    }

    private void createPendingSettlement(Payment payment, BigDecimal eligible, BigDecimal commission) {
        PaymentSettlement settlement = settlementRepository.findByPayment_Id(payment.getId())
                .orElseGet(PaymentSettlement::new);
        settlement.setPayment(payment);
        settlement.setShopkeeper(payment.getOrder().getShop().getShopkeeper());
        settlement.setGrossAmount(eligible);
        settlement.setCommissionAmount(commission);
        settlement.setNetAmount(payment.getShopkeeperPayableAmount());
        settlement.setSettlementStatus("PENDING");
        settlement.setIdempotencyKey("payment-settlement-" + payment.getId());
        settlementRepository.save(settlement);
    }

    private void restoreOrderStock(Long orderId) {
        List<OrderItem> items = orderItemRepository.findAllByOrder_IdOrderByIdAsc(orderId);
        java.util.LinkedHashMap<Long, Integer> quantities = new java.util.LinkedHashMap<>();
        for (OrderItem item : items) {
            if (item.getProduct() != null) {
                quantities.merge(item.getProduct().getId(), item.getQuantity(), Integer::sum);
            }
        }
        if (!quantities.isEmpty()) {
            inventoryService.restoreOrderStock(quantities, orderId, "Online payment failed");
        }
    }

    private void saveStatusHistory(Order order, OrderStatus previous, OrderStatus next, User actor, String notes) {
        OrderStatusHistory history = new OrderStatusHistory();
        history.setOrder(order);
        history.setPreviousStatus(previous.name());
        history.setNewStatus(next.name());
        history.setChangedBy(actor);
        history.setNotes(notes);
        historyRepository.save(history);
    }

    private PaymentTransaction saveTransaction(Payment payment, String type, String status, BigDecimal amount,
                                               String gatewayTransactionId, String gatewayReference,
                                               String responsePayload) {
        PaymentTransaction transaction = new PaymentTransaction();
        transaction.setPayment(payment);
        transaction.setTransactionType(type);
        transaction.setTransactionStatus(status);
        transaction.setAmount(amount == null ? ZERO : amount);
        transaction.setGatewayTransactionId(gatewayTransactionId);
        transaction.setGatewayReference(gatewayReference);
        transaction.setResponsePayload(null);
        transaction.setNotes(responsePayload);
        return transactionRepository.save(transaction);
    }

    private PaymentSessionResponse sessionResponse(Payment payment) {
        return new PaymentSessionResponse(payment.getId(), payment.getOrder().getId(), payment.getGateway(),
                payment.getGatewayOrderId(), payment.getPaymentSessionId(), payment.getPaymentStatus(),
                payment.getAmount(), payment.getCurrency());
    }

    private PaymentResponse response(Payment payment) {
        List<PaymentTransactionResponse> transactions = transactionRepository
                .findAllByPayment_IdOrderByCreatedAtAscIdAsc(payment.getId()).stream()
                .map(item -> new PaymentTransactionResponse(item.getId(), item.getGatewayTransactionId(),
                        item.getTransactionType(), item.getTransactionStatus(), item.getAmount(),
                        item.getGatewayReference(), item.getNotes(), item.getCreatedAt()))
                .toList();
        BigDecimal commission = commissionRepository.findByPayment_Id(payment.getId())
                .map(PlatformCommission::getCommissionAmount).orElse(ZERO);
        String settlementStatus = settlementRepository.findByPayment_Id(payment.getId())
                .map(PaymentSettlement::getSettlementStatus).orElse(null);
        return new PaymentResponse(payment.getId(), payment.getOrder().getId(),
                payment.getOrder().getOrderNumber(), payment.getGateway(), payment.getGatewayOrderId(),
                payment.getPaymentStatus(), payment.getAmount(), payment.getGatewayChargeAmount(),
                payment.getRefundAmount(), commission, payment.getShopkeeperPayableAmount(), settlementStatus,
                payment.getCurrency(), transactions);
    }

    private BigDecimal eligibleAmount(Order order) {
        return order.getSubtotal().subtract(order.getDiscountAmount()).max(ZERO)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal commissionFor(BigDecimal eligibleAmount) {
        return eligibleAmount.multiply(COMMISSION_RATE).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal decimal(JsonNode node) {
        return node == null || node.isMissingNode() || node.isNull() || !node.isNumber()
                ? null : node.decimalValue();
    }

    private BigDecimal decimal(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return new BigDecimal(value.toString());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private String string(Object value) {
        return value == null ? null : value.toString();
    }

    private String normalizeRefundStatus(String status) {
        if (status == null) {
            return "PENDING";
        }
        return switch (status.toUpperCase()) {
            case "SUCCESS" -> "SUCCESS";
            case "FAILED" -> "FAILED";
            default -> "PENDING";
        };
    }

    private ApiException paymentNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "PAYMENT_NOT_FOUND", "Payment not found");
    }
}
