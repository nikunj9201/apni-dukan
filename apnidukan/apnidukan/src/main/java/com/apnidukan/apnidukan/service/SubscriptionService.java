package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.dto.request.SubscriptionPlanRequest;
import com.apnidukan.apnidukan.dto.response.SubscriptionHistoryResponse;
import com.apnidukan.apnidukan.dto.response.SubscriptionPaymentResponse;
import com.apnidukan.apnidukan.dto.response.SubscriptionPlanResponse;
import com.apnidukan.apnidukan.dto.response.SubscriptionResponse;
import com.apnidukan.apnidukan.entity.Shopkeeper;
import com.apnidukan.apnidukan.entity.Subscription;
import com.apnidukan.apnidukan.entity.SubscriptionHistory;
import com.apnidukan.apnidukan.entity.SubscriptionPayment;
import com.apnidukan.apnidukan.entity.SubscriptionPlan;
import com.apnidukan.apnidukan.entity.SubscriptionWebhookEvent;
import com.apnidukan.apnidukan.entity.User;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.notification.SubscriptionEmailEvent;
import com.apnidukan.apnidukan.payment.CashfreeWebhookVerifier;
import com.apnidukan.apnidukan.payment.GatewayOrderRequest;
import com.apnidukan.apnidukan.payment.GatewayOrderResponse;
import com.apnidukan.apnidukan.payment.PaymentGatewayProvider;
import com.apnidukan.apnidukan.repository.EmailNotificationLogRepository;
import com.apnidukan.apnidukan.repository.ShopkeeperRepository;
import com.apnidukan.apnidukan.repository.SubscriptionHistoryRepository;
import com.apnidukan.apnidukan.repository.SubscriptionPaymentRepository;
import com.apnidukan.apnidukan.repository.SubscriptionPlanRepository;
import com.apnidukan.apnidukan.repository.SubscriptionRepository;
import com.apnidukan.apnidukan.repository.SubscriptionWebhookEventRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class SubscriptionService {
    private final SubscriptionPlanRepository planRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPaymentRepository paymentRepository;
    private final SubscriptionHistoryRepository historyRepository;
    private final SubscriptionWebhookEventRepository webhookRepository;
    private final ShopkeeperRepository shopkeeperRepository;
    private final EmailNotificationLogRepository emailLogRepository;
    private final PaymentGatewayProvider gateway;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final String webhookSecret;

    public SubscriptionService(SubscriptionPlanRepository planRepository,
                               SubscriptionRepository subscriptionRepository,
                               SubscriptionPaymentRepository paymentRepository,
                               SubscriptionHistoryRepository historyRepository,
                               SubscriptionWebhookEventRepository webhookRepository,
                               ShopkeeperRepository shopkeeperRepository,
                               EmailNotificationLogRepository emailLogRepository,
                               PaymentGatewayProvider gateway, ObjectMapper objectMapper,
                               ApplicationEventPublisher eventPublisher,
                               @Value("${payments.cashfree.webhook-secret:}") String webhookSecret) {
        this.planRepository = planRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.paymentRepository = paymentRepository;
        this.historyRepository = historyRepository;
        this.webhookRepository = webhookRepository;
        this.shopkeeperRepository = shopkeeperRepository;
        this.emailLogRepository = emailLogRepository;
        this.gateway = gateway;
        this.objectMapper = objectMapper;
        this.eventPublisher = eventPublisher;
        this.webhookSecret = webhookSecret;
    }

    @Transactional
    public SubscriptionPlanResponse createPlan(SubscriptionPlanRequest request) {
        if (planRepository.existsByPlanCodeIgnoreCase(request.planCode().trim())) {
            throw conflict("PLAN_CODE_EXISTS", "Subscription plan code is already in use");
        }
        SubscriptionPlan plan = new SubscriptionPlan();
        applyPlanRequest(plan, request);
        plan.setActive(true);
        return planResponse(planRepository.save(plan));
    }

    @Transactional
    public SubscriptionPlanResponse updatePlan(Long planId, SubscriptionPlanRequest request) {
        SubscriptionPlan plan = planRepository.findById(planId).orElseThrow(this::planNotFound);
        if (planRepository.existsByPlanCodeIgnoreCaseAndIdNot(request.planCode().trim(), planId)) {
            throw conflict("PLAN_CODE_EXISTS", "Subscription plan code is already in use");
        }
        applyPlanRequest(plan, request);
        return planResponse(plan);
    }

    @Transactional
    public SubscriptionPlanResponse setPlanActive(Long planId, boolean active) {
        SubscriptionPlan plan = planRepository.findById(planId).orElseThrow(this::planNotFound);
        plan.setActive(active);
        return planResponse(plan);
    }

    @Transactional(readOnly = true)
    public List<SubscriptionPlanResponse> availablePlans() {
        return planRepository.findAllByActiveTrueOrderByPriceAsc().stream().map(this::planResponse).toList();
    }

    @Transactional
    public SubscriptionPaymentResponse purchase(Long userId, Long planId) {
        Shopkeeper shopkeeper = shopkeeperRepository.findLockedByUserId(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "SHOPKEEPER_NOT_FOUND", "Shopkeeper profile not found"));
        SubscriptionPlan plan = planRepository.findByIdAndActiveTrue(planId).orElseThrow(this::planNotFound);
        List<Subscription> currentCandidates = subscriptionRepository
                .findCurrentCandidatesLocked(shopkeeper.getId());
        if (currentCandidates.stream().anyMatch(subscription ->
                "PENDING".equals(subscription.getSubscriptionStatus()))) {
            throw conflict("SUBSCRIPTION_PAYMENT_PENDING",
                    "A subscription payment is already pending for this shopkeeper");
        }

        Subscription subscription = new Subscription();
        subscription.setShopkeeper(shopkeeper);
        subscription.setPlan(plan);
        subscription.setSubscriptionStatus("PENDING");
        subscription.setPaymentStatus(plan.getPrice().signum() == 0 ? "NOT_REQUIRED" : "PENDING");
        subscription.setAutoRenew(false);
        subscription = subscriptionRepository.saveAndFlush(subscription);

        if (plan.getPrice().signum() == 0) {
            activate(subscription, null, "PURCHASED", "Free subscription activated");
            return new SubscriptionPaymentResponse(subscription.getId(), subscription.getSubscriptionStatus(),
                    subscription.getPaymentStatus(), null, null, null, plan.getPrice(), "INR",
                    subscription.getStartsAt(), subscription.getExpiresAt(),
                    "Subscription activated");
        }
        if (shopkeeper.getUser().getMobileNumber() == null
                || shopkeeper.getUser().getMobileNumber().isBlank()
                || !shopkeeper.getUser().isMobileVerified()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SHOPKEEPER_PHONE_REQUIRED",
                    "A verified mobile number is required to start subscription payment");
        }

        String key = "subscription-" + subscription.getId() + "-" + UUID.randomUUID().toString().replace("-", "");
        SubscriptionPayment payment = new SubscriptionPayment();
        payment.setSubscription(subscription);
        payment.setGateway(gateway.gatewayName());
        payment.setAmount(plan.getPrice());
        payment.setCurrency("INR");
        payment.setPaymentStatus("PENDING");
        payment.setIdempotencyKey(key);
        payment = paymentRepository.saveAndFlush(payment);
        GatewayOrderResponse gatewayOrder = gateway.createOrder(new GatewayOrderRequest(
                "SUB-" + subscription.getId(), payment.getAmount(), payment.getCurrency(),
                "SHOPKEEPER-" + shopkeeper.getId(), shopkeeper.getUser().getFullName(),
                shopkeeper.getUser().getEmail(), shopkeeper.getUser().getMobileNumber(),
                null, null, key));
        payment.setGatewayOrderId(gatewayOrder.gatewayOrderId());
        payment.setPaymentSessionId(gatewayOrder.paymentSessionId());
        history(subscription, null, "PAYMENT_PENDING", "Subscription payment session created");
        return new SubscriptionPaymentResponse(subscription.getId(), subscription.getSubscriptionStatus(),
                payment.getPaymentStatus(), payment.getGateway(), payment.getGatewayOrderId(),
                payment.getPaymentSessionId(), payment.getAmount(), payment.getCurrency(),
                subscription.getStartsAt(), subscription.getExpiresAt(),
                "Complete the payment session to activate the subscription");
    }

    @Transactional(readOnly = true)
    public SubscriptionResponse current(Long userId) {
        return subscriptionRepository.findCurrentByUser(userId, LocalDateTime.now()).stream()
                .findFirst().map(this::subscriptionResponse)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ACTIVE_SUBSCRIPTION_NOT_FOUND",
                        "No active subscription was found"));
    }

    @Transactional(readOnly = true)
    public List<SubscriptionResponse> history(Long userId) {
        return subscriptionRepository.findHistoryByUser(userId).stream().map(this::subscriptionResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<SubscriptionHistoryResponse> history(Long userId, Long subscriptionId) {
        Subscription subscription = subscriptionRepository.findById(subscriptionId)
                .filter(row -> row.getShopkeeper().getUser().getId().equals(userId))
                .orElseThrow(this::subscriptionNotFound);
        return historyRepository.findAllBySubscription_IdOrderByCreatedAtAscIdAsc(subscription.getId()).stream()
                .map(this::historyResponse).toList();
    }

    @Transactional(readOnly = true)
    public Page<SubscriptionResponse> report(int page, int size) {
        validatePage(page, size);
        return subscriptionRepository.findAllWithDetails(PageRequest.of(page, size))
                .map(this::subscriptionResponse);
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
        JsonNode order = root.path("data").path("order");
        JsonNode paid = root.path("data").path("payment");
        String gatewayOrderId = text(order, "order_id");
        String gatewayTransactionId = text(paid, "cf_payment_id");
        String status = text(paid, "payment_status");
        if (gatewayOrderId == null || gatewayTransactionId == null || status == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_WEBHOOK_PAYLOAD",
                    "Cashfree subscription webhook is missing payment references");
        }
        SubscriptionPayment payment = paymentRepository.findLockedByGatewayOrderId(gatewayOrderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SUBSCRIPTION_PAYMENT_NOT_FOUND",
                        "Subscription payment was not found"));
        String eventId = webhookEventId(gatewayTransactionId, status);
        String type = text(root, "type");
        if (webhookRepository.claim(eventId, type == null ? "UNKNOWN" : type) == 0) {
            return;
        }
        BigDecimal amount = decimal(paid.path("payment_amount"));
        if ("SUCCESS".equalsIgnoreCase(status)) {
            if (amount == null || amount.compareTo(payment.getAmount()) != 0) {
                throw conflict("SUBSCRIPTION_PAYMENT_AMOUNT_MISMATCH",
                        "Cashfree subscription payment amount does not match the plan price");
            }
            if ("CAPTURED".equals(payment.getPaymentStatus())) {
                if (!gatewayTransactionId.equals(payment.getGatewayTransactionId())) {
                    payment.setPaymentStatus("DUPLICATE_CAPTURE_REVIEW");
                    history(payment.getSubscription(), null, "PAYMENT_REVIEW",
                            "Additional successful gateway capture requires reconciliation");
                }
            } else if ("PENDING".equals(payment.getPaymentStatus())) {
                payment.setGatewayTransactionId(gatewayTransactionId);
                payment.setPaymentStatus("CAPTURED");
                payment.getSubscription().setPaymentStatus("PAID");
                activate(payment.getSubscription(), null, "PAYMENT_CONFIRMED",
                        "Subscription payment confirmed by Cashfree");
                sendPaymentConfirmation(payment.getSubscription(), payment.getAmount());
            } else {
                payment.setGatewayTransactionId(gatewayTransactionId);
                payment.setPaymentStatus("LATE_CAPTURE_REVIEW");
                payment.getSubscription().setPaymentStatus("LATE_CAPTURE_REVIEW");
                history(payment.getSubscription(), null, "LATE_PAYMENT_REVIEW",
                        "Payment captured after subscription was no longer pending; manual review required");
            }
        } else if ("FAILED".equalsIgnoreCase(status) || "USER_DROPPED".equalsIgnoreCase(status)) {
            if ("PENDING".equals(payment.getPaymentStatus())) {
                payment.setPaymentStatus("FAILED");
                payment.getSubscription().setPaymentStatus("FAILED");
                payment.getSubscription().setSubscriptionStatus("CANCELLED");
                history(payment.getSubscription(), null, "PAYMENT_FAILED", "Cashfree payment failed");
            }
        } else {
            webhookRepository.markProcessed(eventId, payment.getId(), "IGNORED");
            return;
        }
        webhookRepository.markProcessed(eventId, payment.getId(), "PROCESSED");
    }

    @Transactional
    public int expireSubscriptions() {
        int expired = 0;
        List<Subscription> candidates;
        do {
            candidates = subscriptionRepository.findExpired(LocalDateTime.now(), PageRequest.of(0, 500));
            for (Subscription candidate : candidates) {
                Subscription subscription = subscriptionRepository.findLockedById(candidate.getId()).orElseThrow();
                if ("ACTIVE".equals(subscription.getSubscriptionStatus())
                        && subscription.getExpiresAt() != null
                        && !subscription.getExpiresAt().isAfter(LocalDateTime.now())) {
                    subscription.setSubscriptionStatus("EXPIRED");
                    history(subscription, null, "EXPIRED", "Subscription term expired");
                    expired++;
                }
            }
        } while (candidates.size() == 500);
        return expired;
    }

    @Transactional
    public int sendExpiryReminders() {
        LocalDateTime now = LocalDateTime.now();
        int sent = 0;
        for (int days : List.of(7, 1)) {
            LocalDateTime from = now.plusDays(days).toLocalDate().atStartOfDay();
            LocalDateTime to = from.plusDays(1);
            for (Subscription subscription : subscriptionRepository.findExpiringBetween(from, to)) {
                String key = "subscription-expiry-" + subscription.getId() + "-" + days
                        + "-" + subscription.getExpiresAt().toLocalDate();
                if (publishEmail(subscription, key, "SUBSCRIPTION_EXPIRY_REMINDER",
                        "Subscription expiry reminder",
                        "Your " + subscription.getPlan().getPlanName() + " subscription expires on "
                                + subscription.getExpiresAt() + ". Renew to avoid interruption.")) {
                    sent++;
                }
            }
        }
        return sent;
    }

    private void activate(Subscription subscription, User actor, String eventType, String note) {
        LocalDateTime now = LocalDateTime.now();
        Shopkeeper shopkeeper = shopkeeperRepository.findLockedByUserId(subscription.getShopkeeper().getUser().getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "SHOPKEEPER_NOT_FOUND", "Shopkeeper profile not found"));
        List<Subscription> candidates = subscriptionRepository.findCurrentCandidatesLocked(shopkeeper.getId());
        LocalDateTime start = candidates.stream()
                .filter(current -> !current.getId().equals(subscription.getId()))
                .filter(current -> "ACTIVE".equals(current.getSubscriptionStatus()))
                .map(Subscription::getExpiresAt)
                .filter(expiry -> expiry == null || expiry.isAfter(now))
                .max(Comparator.nullsLast(Comparator.naturalOrder()))
                .map(expiry -> expiry == null ? now : expiry)
                .orElse(now);
        subscription.setStartsAt(start);
        subscription.setExpiresAt(start.plusMonths("YEARLY".equals(subscription.getPlan().getBillingPeriod())
                ? 12 : 1));
        subscription.setSubscriptionStatus("ACTIVE");
        if (!"NOT_REQUIRED".equals(subscription.getPaymentStatus())) {
            subscription.setPaymentStatus("PAID");
        }
        history(subscription, actor, eventType, note);
    }

    private void applyPlanRequest(SubscriptionPlan plan, SubscriptionPlanRequest request) {
        if (request.price() == null || request.price().signum() < 0
                || request.price().scale() > 2 || request.billingPeriod() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SUBSCRIPTION_PLAN",
                    "Plan price and billing period are required and price must be non-negative with at most two decimals");
        }
        String limits = request.limitsConfig() == null || request.limitsConfig().isBlank()
                ? "{}" : request.limitsConfig();
        try {
            JsonNode limitsNode = objectMapper.readTree(limits);
            if (limitsNode == null || !limitsNode.isObject()) {
                throw new IllegalArgumentException("limitsConfig must be a JSON object");
            }
            plan.setLimitsConfig(objectMapper.writeValueAsString(limitsNode));
        } catch (Exception exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PLAN_LIMITS",
                    "limitsConfig must contain a valid JSON object");
        }
        plan.setPlanCode(request.planCode().trim().toUpperCase());
        plan.setPlanName(request.planName().trim());
        plan.setDescription(request.description() == null ? null : request.description().trim());
        plan.setPrice(request.price().setScale(2));
        plan.setBillingPeriod(request.billingPeriod());
    }

    private void history(Subscription subscription, User actor, String eventType, String notes) {
        SubscriptionHistory history = new SubscriptionHistory();
        history.setSubscription(subscription);
        history.setChangedBy(actor);
        history.setEventType(eventType);
        history.setSubscriptionStatus(subscription.getSubscriptionStatus());
        history.setPaymentStatus(subscription.getPaymentStatus());
        history.setNotes(notes);
        historyRepository.save(history);
    }

    private void sendPaymentConfirmation(Subscription subscription, BigDecimal amount) {
        publishEmail(subscription, "subscription-payment-" + subscription.getId(),
                "SUBSCRIPTION_PAYMENT_CONFIRMED", "Subscription payment confirmed",
                "Payment of INR " + amount + " was confirmed for your "
                        + subscription.getPlan().getPlanName() + " subscription. It is active until "
                        + subscription.getExpiresAt() + ".");
    }

    private boolean publishEmail(Subscription subscription, String key, String type,
                                 String subject, String message) {
        User user = subscription.getShopkeeper().getUser();
        if (user.getEmail() == null || user.getEmail().isBlank()
                || emailLogRepository.existsByIdempotencyKey(key)) {
            return false;
        }
        int claimed = emailLogRepository.claimNotification(user.getEmail(), type, subject,
                "SUBSCRIPTION", subscription.getId(), key);
        if (claimed == 0) {
            return false;
        }
        var log = emailLogRepository.findByIdempotencyKey(key)
                .orElseThrow(() -> new IllegalStateException("Subscription email claim was not persisted"));
        eventPublisher.publishEvent(new SubscriptionEmailEvent(log.getId(), user.getEmail(),
                subject, user.getFullName(), message, type));
        return true;
    }

    private SubscriptionPlanResponse planResponse(SubscriptionPlan plan) {
        return new SubscriptionPlanResponse(plan.getId(), plan.getPlanCode(), plan.getPlanName(),
                plan.getDescription(), plan.getPrice(), plan.getBillingPeriod(), plan.getLimitsConfig(),
                plan.isActive(), plan.getCreatedAt(), plan.getUpdatedAt());
    }

    private SubscriptionResponse subscriptionResponse(Subscription subscription) {
        return new SubscriptionResponse(subscription.getId(), subscription.getShopkeeper().getId(),
                subscription.getPlan().getId(), subscription.getPlan().getPlanCode(),
                subscription.getPlan().getPlanName(), subscription.getPlan().getBillingPeriod(),
                subscription.getSubscriptionStatus(), subscription.getPaymentStatus(),
                subscription.getStartsAt(), subscription.getExpiresAt(), subscription.isAutoRenew());
    }

    private SubscriptionHistoryResponse historyResponse(SubscriptionHistory history) {
        return new SubscriptionHistoryResponse(history.getId(), history.getEventType(),
                history.getSubscriptionStatus(), history.getPaymentStatus(), history.getNotes(),
                history.getCreatedAt());
    }

    private BigDecimal decimal(JsonNode node) {
        return node == null || node.isMissingNode() || node.isNull() || !node.isNumber()
                ? null : node.decimalValue();
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private String webhookEventId(String transactionId, String status) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((transactionId + "-" + status).getBytes(StandardCharsets.UTF_8));
            return "sub-" + java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PAGE",
                    "page must be non-negative and size must be between 1 and 100");
        }
    }

    private ApiException planNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "SUBSCRIPTION_PLAN_NOT_FOUND",
                "An active subscription plan was not found");
    }

    private ApiException subscriptionNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "SUBSCRIPTION_NOT_FOUND", "Subscription not found");
    }

    private ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }
}
