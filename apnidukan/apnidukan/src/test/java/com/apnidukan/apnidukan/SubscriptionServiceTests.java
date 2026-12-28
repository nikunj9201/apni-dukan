package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.dto.request.SubscriptionPlanRequest;
import com.apnidukan.apnidukan.controller.AdminSubscriptionController;
import com.apnidukan.apnidukan.controller.ShopkeeperSubscriptionController;
import com.apnidukan.apnidukan.entity.EmailNotificationLog;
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
import com.apnidukan.apnidukan.payment.GatewayOrderResponse;
import com.apnidukan.apnidukan.payment.PaymentGatewayProvider;
import com.apnidukan.apnidukan.repository.EmailNotificationLogRepository;
import com.apnidukan.apnidukan.repository.ShopkeeperRepository;
import com.apnidukan.apnidukan.repository.SubscriptionHistoryRepository;
import com.apnidukan.apnidukan.repository.SubscriptionPaymentRepository;
import com.apnidukan.apnidukan.repository.SubscriptionPlanRepository;
import com.apnidukan.apnidukan.repository.SubscriptionRepository;
import com.apnidukan.apnidukan.repository.SubscriptionWebhookEventRepository;
import com.apnidukan.apnidukan.service.SubscriptionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubscriptionServiceTests {
    @Mock private SubscriptionPlanRepository planRepository;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private SubscriptionPaymentRepository paymentRepository;
    @Mock private SubscriptionHistoryRepository historyRepository;
    @Mock private SubscriptionWebhookEventRepository webhookRepository;
    @Mock private ShopkeeperRepository shopkeeperRepository;
    @Mock private EmailNotificationLogRepository emailLogRepository;
    @Mock private PaymentGatewayProvider gateway;
    @Mock private ApplicationEventPublisher eventPublisher;

    private SubscriptionService service;

    @BeforeEach
    void setUp() {
        service = new SubscriptionService(planRepository, subscriptionRepository, paymentRepository,
                historyRepository, webhookRepository, shopkeeperRepository, emailLogRepository,
                gateway, new ObjectMapper(), eventPublisher, "subscription-secret");
    }

    @Test
    void adminCreatesPlanFromValidatedDatabaseValues() {
        when(planRepository.existsByPlanCodeIgnoreCase("monthly_pro")).thenReturn(false);
        when(planRepository.save(any(SubscriptionPlan.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        SubscriptionPlanRequest request = new SubscriptionPlanRequest("monthly_pro", "Monthly Pro",
                "For growing shops", new BigDecimal("499.00"), "MONTHLY", "{\"shops\":2}");

        var response = service.createPlan(request);

        assertEquals("MONTHLY_PRO", response.planCode());
        assertEquals(new BigDecimal("499.00"), response.price());
        assertEquals("MONTHLY", response.billingPeriod());
        assertEquals("{\"shops\":2}", response.limitsConfig());
    }

    @Test
    void rejectsDuplicatePlanCodeAndInvalidPlanLimits() {
        when(planRepository.existsByPlanCodeIgnoreCase("MONTHLY_PRO")).thenReturn(true);
        ApiException duplicate = assertThrows(ApiException.class, () -> service.createPlan(
                new SubscriptionPlanRequest("MONTHLY_PRO", "Monthly Pro", null,
                        new BigDecimal("5.00"), "MONTHLY", "{}")));
        assertEquals("PLAN_CODE_EXISTS", duplicate.getCode());

        when(planRepository.existsByPlanCodeIgnoreCase("BAD")).thenReturn(false);
        ApiException invalid = assertThrows(ApiException.class, () -> service.createPlan(
                new SubscriptionPlanRequest("BAD", "Bad plan", null,
                        new BigDecimal("5.00"), "MONTHLY", "not-json")));
        assertEquals("INVALID_PLAN_LIMITS", invalid.getCode());
    }

    @Test
    void deactivatesPlanAndOnlyListsActivePlans() {
        SubscriptionPlan plan = plan(3L, "MONTHLY", "20.00");
        when(planRepository.findById(3L)).thenReturn(Optional.of(plan));
        when(planRepository.findAllByActiveTrueOrderByPriceAsc()).thenReturn(List.of(plan));

        var response = service.setPlanActive(3L, false);

        assertEquals(false, response.active());
        assertEquals(1, service.availablePlans().size());
        verify(planRepository).findAllByActiveTrueOrderByPriceAsc();
    }

    @Test
    void createsGatewaySessionUsingPlanPriceAndLeavesSubscriptionPending() {
        Shopkeeper shopkeeper = shopkeeper(10L, 7L);
        SubscriptionPlan plan = plan(4L, "MONTHLY", "499.00");
        when(shopkeeperRepository.findLockedByUserId(7L)).thenReturn(Optional.of(shopkeeper));
        when(planRepository.findByIdAndActiveTrue(4L)).thenReturn(Optional.of(plan));
        when(subscriptionRepository.findCurrentCandidatesLocked(10L)).thenReturn(List.of());
        when(subscriptionRepository.saveAndFlush(any(Subscription.class))).thenAnswer(invocation -> {
            Subscription subscription = invocation.getArgument(0);
            subscription.setId(40L);
            return subscription;
        });
        when(paymentRepository.saveAndFlush(any(SubscriptionPayment.class))).thenAnswer(invocation -> {
            SubscriptionPayment payment = invocation.getArgument(0);
            payment.setId(50L);
            return payment;
        });
        when(gateway.gatewayName()).thenReturn("CASHFREE");
        when(gateway.createOrder(any())).thenReturn(new GatewayOrderResponse("cf_sub_40", "session_40"));
        when(historyRepository.save(any(SubscriptionHistory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.purchase(7L, 4L);

        assertEquals(new BigDecimal("499.00"), response.amount());
        assertEquals("PENDING", response.subscriptionStatus());
        assertEquals("PENDING", response.paymentStatus());
        assertEquals("session_40", response.paymentSessionId());
        verify(gateway).createOrder(org.mockito.ArgumentMatchers.argThat(request ->
                new BigDecimal("499.00").compareTo(request.amount()) == 0));
    }

    @Test
    void freePlanActivatesImmediatelyWithConfiguredPeriodAndHistory() {
        Shopkeeper shopkeeper = shopkeeper(10L, 7L);
        SubscriptionPlan plan = plan(4L, "YEARLY", "0.00");
        when(shopkeeperRepository.findLockedByUserId(7L)).thenReturn(Optional.of(shopkeeper));
        when(planRepository.findByIdAndActiveTrue(4L)).thenReturn(Optional.of(plan));
        when(subscriptionRepository.findCurrentCandidatesLocked(10L)).thenReturn(List.of());
        when(subscriptionRepository.saveAndFlush(any(Subscription.class))).thenAnswer(invocation -> {
            Subscription subscription = invocation.getArgument(0);
            subscription.setId(40L);
            return subscription;
        });
        when(historyRepository.save(any(SubscriptionHistory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.purchase(7L, 4L);

        assertEquals("ACTIVE", response.subscriptionStatus());
        assertEquals("NOT_REQUIRED", response.paymentStatus());
        assertEquals(response.expiresAt(), response.startsAt().plusYears(1));
        verify(gateway, never()).createOrder(any());
    }

    @Test
    void rejectsAnotherPurchaseWhilePaymentIsPending() {
        Shopkeeper shopkeeper = shopkeeper(10L, 7L);
        SubscriptionPlan plan = plan(4L, "MONTHLY", "499.00");
        Subscription pending = new Subscription();
        pending.setSubscriptionStatus("PENDING");
        when(shopkeeperRepository.findLockedByUserId(7L)).thenReturn(Optional.of(shopkeeper));
        when(planRepository.findByIdAndActiveTrue(4L)).thenReturn(Optional.of(plan));
        when(subscriptionRepository.findCurrentCandidatesLocked(10L)).thenReturn(List.of(pending));

        ApiException error = assertThrows(ApiException.class, () -> service.purchase(7L, 4L));

        assertEquals("SUBSCRIPTION_PAYMENT_PENDING", error.getCode());
        verify(subscriptionRepository, never()).saveAndFlush(any());
    }

    @Test
    void activatesSubscriptionOnlyAfterVerifiedPaymentAndStartsRenewalAtExistingExpiry() throws Exception {
        SubscriptionPlan plan = plan(4L, "MONTHLY", "499.00");
        Shopkeeper owner = shopkeeper(10L, 7L);
        SubscriptionPayment payment = new SubscriptionPayment();
        payment.setId(50L);
        payment.setAmount(new BigDecimal("499.00"));
        payment.setPaymentStatus("PENDING");
        Subscription subscription = new Subscription();
        subscription.setId(40L);
        subscription.setPlan(plan);
        subscription.setShopkeeper(owner);
        subscription.setSubscriptionStatus("PENDING");
        subscription.setPaymentStatus("PENDING");
        payment.setSubscription(subscription);
        Subscription activeRenewalTarget = new Subscription();
        LocalDateTime future = LocalDateTime.now().plusDays(12);
        activeRenewalTarget.setId(39L);
        activeRenewalTarget.setSubscriptionStatus("ACTIVE");
        activeRenewalTarget.setExpiresAt(future);
        when(paymentRepository.findLockedByGatewayOrderId("cf_sub_40")).thenReturn(Optional.of(payment));
        when(webhookRepository.claim(webhookEventId("tx_1", "SUCCESS"), "PAYMENT_SUCCESS_WEBHOOK"))
                .thenReturn(1);
        when(shopkeeperRepository.findLockedByUserId(7L)).thenReturn(Optional.of(owner));
        when(subscriptionRepository.findCurrentCandidatesLocked(10L))
                .thenReturn(List.of(subscription, activeRenewalTarget));
        when(webhookRepository.markProcessed(webhookEventId("tx_1", "SUCCESS"), 50L, "PROCESSED")).thenReturn(1);
        when(historyRepository.save(any(SubscriptionHistory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(emailLogRepository.existsByIdempotencyKey("subscription-payment-40")).thenReturn(false);
        when(emailLogRepository.claimNotification("owner@example.test", "SUBSCRIPTION_PAYMENT_CONFIRMED",
                "Subscription payment confirmed", "SUBSCRIPTION", 40L,
                "subscription-payment-40")).thenReturn(1);
        EmailNotificationLog notification = new EmailNotificationLog();
        notification.setId(88L);
        when(emailLogRepository.findByIdempotencyKey("subscription-payment-40"))
                .thenReturn(Optional.of(notification));
        String body = webhookBody("cf_sub_40", "tx_1", "SUCCESS", "499.00");

        service.acceptCashfreeWebhook("1730000000", signature("1730000000", body), body);

        assertEquals("ACTIVE", subscription.getSubscriptionStatus());
        assertEquals("PAID", subscription.getPaymentStatus());
        assertEquals("CAPTURED", payment.getPaymentStatus());
        assertEquals("tx_1", payment.getGatewayTransactionId());
        assertEquals(future, subscription.getStartsAt());
        verify(eventPublisher).publishEvent(any(SubscriptionEmailEvent.class));
        verify(webhookRepository).markProcessed(webhookEventId("tx_1", "SUCCESS"), 50L, "PROCESSED");
    }

    @Test
    void rejectsPaymentWebhookWithInvalidSignatureOrMismatchedAmount() throws Exception {
        ApiException signatureError = assertThrows(ApiException.class,
                () -> service.acceptCashfreeWebhook("1730000000", "invalid", "{}"));
        assertEquals("INVALID_WEBHOOK_SIGNATURE", signatureError.getCode());

        SubscriptionPayment payment = pendingPayment();
        when(paymentRepository.findLockedByGatewayOrderId("cf_sub_40")).thenReturn(Optional.of(payment));
        when(webhookRepository.claim(webhookEventId("tx_1", "SUCCESS"), "PAYMENT_SUCCESS_WEBHOOK"))
                .thenReturn(1);
        String body = webhookBody("cf_sub_40", "tx_1", "SUCCESS", "1.00");

        ApiException amountError = assertThrows(ApiException.class, () -> service.acceptCashfreeWebhook(
                "1730000000", signature("1730000000", body), body));

        assertEquals("SUBSCRIPTION_PAYMENT_AMOUNT_MISMATCH", amountError.getCode());
        assertEquals("PENDING", payment.getSubscription().getSubscriptionStatus());
        verify(webhookRepository, never()).markProcessed(any(), any(), any());
    }

    @Test
    void duplicatePaymentWebhookDoesNotReactivateOrSendSecondConfirmation() throws Exception {
        SubscriptionPayment payment = pendingPayment();
        when(paymentRepository.findLockedByGatewayOrderId("cf_sub_40")).thenReturn(Optional.of(payment));
        when(webhookRepository.claim(webhookEventId("tx_1", "SUCCESS"), "PAYMENT_SUCCESS_WEBHOOK"))
                .thenReturn(0);
        String body = webhookBody("cf_sub_40", "tx_1", "SUCCESS", "499.00");

        service.acceptCashfreeWebhook("1730000000", signature("1730000000", body), body);

        assertEquals("PENDING", payment.getSubscription().getSubscriptionStatus());
        verify(subscriptionRepository, never()).findCurrentCandidatesLocked(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void failedPaymentDoesNotActivateSubscription() throws Exception {
        SubscriptionPayment payment = pendingPayment();
        when(paymentRepository.findLockedByGatewayOrderId("cf_sub_40")).thenReturn(Optional.of(payment));
        when(webhookRepository.claim(webhookEventId("tx_1", "FAILED"), "PAYMENT_FAILED_WEBHOOK")).thenReturn(1);
        when(historyRepository.save(any(SubscriptionHistory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        String body = webhookBody("cf_sub_40", "tx_1", "FAILED", "499.00");

        service.acceptCashfreeWebhook("1730000000", signature("1730000000", body), body);

        assertEquals("CANCELLED", payment.getSubscription().getSubscriptionStatus());
        assertEquals("FAILED", payment.getSubscription().getPaymentStatus());
        assertEquals("FAILED", payment.getPaymentStatus());
    }

    @Test
    void schedulerExpiresDueSubscriptionAndRecordsHistory() {
        Subscription candidate = new Subscription();
        candidate.setId(40L);
        Subscription expired = new Subscription();
        expired.setId(40L);
        expired.setSubscriptionStatus("ACTIVE");
        expired.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        when(subscriptionRepository.findExpired(any(), any())).thenReturn(List.of(candidate));
        when(subscriptionRepository.findLockedById(40L)).thenReturn(Optional.of(expired));
        when(historyRepository.save(any(SubscriptionHistory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        assertEquals(1, service.expireSubscriptions());

        assertEquals("EXPIRED", expired.getSubscriptionStatus());
        verify(historyRepository).save(org.mockito.ArgumentMatchers.argThat(history ->
                "EXPIRED".equals(history.getEventType())));
    }

    @Test
    void expiryReminderEmailIsClaimedOnceAndSentAfterCommit() {
        Subscription subscription = new Subscription();
        subscription.setId(40L);
        subscription.setPlan(plan(4L, "MONTHLY", "499.00"));
        subscription.setShopkeeper(shopkeeper(10L, 7L));
        subscription.setExpiresAt(LocalDateTime.now().plusDays(7).toLocalDate()
                .atStartOfDay().plusHours(12));
        when(subscriptionRepository.findExpiringBetween(any(), any()))
                .thenReturn(List.of(subscription), List.of());
        when(emailLogRepository.existsByIdempotencyKey(any())).thenReturn(false);
        when(emailLogRepository.claimNotification(any(), any(), any(), any(), any(), any())).thenReturn(1);
        EmailNotificationLog log = new EmailNotificationLog();
        log.setId(88L);
        when(emailLogRepository.findByIdempotencyKey(any())).thenReturn(Optional.of(log));

        assertEquals(1, service.sendExpiryReminders());

        verify(eventPublisher).publishEvent(org.mockito.ArgumentMatchers.argThat((Object event) ->
                event instanceof SubscriptionEmailEvent email
                        && "SUBSCRIPTION_EXPIRY_REMINDER".equals(email.notificationType())));
    }

    @Test
    void preventsReadingSubscriptionHistoryOwnedByAnotherShopkeeper() {
        when(subscriptionRepository.findById(40L)).thenReturn(Optional.empty());

        ApiException error = assertThrows(ApiException.class, () -> service.history(7L, 40L));

        assertEquals("SUBSCRIPTION_NOT_FOUND", error.getCode());
        verify(historyRepository, never()).findAllBySubscription_IdOrderByCreatedAtAscIdAsc(40L);
    }

    @Test
    void restrictsPlanModificationToAdminsAndSubscriptionAccessToShopkeepers() {
        assertEquals("hasRole('ADMIN')",
                AdminSubscriptionController.class.getAnnotation(PreAuthorize.class).value());
        assertEquals("hasRole('SHOPKEEPER')",
                ShopkeeperSubscriptionController.class.getAnnotation(PreAuthorize.class).value());
    }

    private SubscriptionPayment pendingPayment() {
        Subscription subscription = new Subscription();
        subscription.setId(40L);
        subscription.setPlan(plan(4L, "MONTHLY", "499.00"));
        subscription.setShopkeeper(shopkeeper(10L, 7L));
        subscription.setSubscriptionStatus("PENDING");
        subscription.setPaymentStatus("PENDING");
        SubscriptionPayment payment = new SubscriptionPayment();
        payment.setId(50L);
        payment.setGatewayOrderId("cf_sub_40");
        payment.setAmount(new BigDecimal("499.00"));
        payment.setPaymentStatus("PENDING");
        payment.setSubscription(subscription);
        return payment;
    }

    private SubscriptionPlan plan(Long id, String period, String price) {
        SubscriptionPlan plan = new SubscriptionPlan();
        plan.setId(id);
        plan.setPlanCode("TEST_PLAN");
        plan.setPlanName("Test plan");
        plan.setPrice(new BigDecimal(price));
        plan.setBillingPeriod(period);
        plan.setLimitsConfig("{}");
        plan.setActive(true);
        return plan;
    }

    private Shopkeeper shopkeeper(Long id, Long userId) {
        User user = new User();
        user.setId(userId);
        user.setEmail("owner@example.test");
        user.setFullName("Shop Owner");
        user.setMobileNumber("9876543210");
        user.setMobileVerified(true);
        Shopkeeper shopkeeper = new Shopkeeper();
        shopkeeper.setId(id);
        shopkeeper.setUser(user);
        return shopkeeper;
    }

    private String webhookBody(String orderId, String transactionId, String status, String amount) {
        return """
                {"type":"PAYMENT_%s_WEBHOOK","data":{"order":{"order_id":"%s"},
                "payment":{"cf_payment_id":"%s","payment_status":"%s","payment_amount":%s}}}
                """.formatted(status, orderId, transactionId, status, amount);
    }

    private String signature(String timestamp, String body) throws Exception {
        javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
        mac.init(new javax.crypto.spec.SecretKeySpec("subscription-secret".getBytes(StandardCharsets.UTF_8),
                "HmacSHA256"));
        return java.util.Base64.getEncoder().encodeToString(
                mac.doFinal((timestamp + body).getBytes(StandardCharsets.UTF_8)));
    }

    private String webhookEventId(String transactionId, String status) throws Exception {
        byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest((transactionId + "-" + status).getBytes(StandardCharsets.UTF_8));
        return "sub-" + java.util.HexFormat.of().formatHex(digest);
    }
}
