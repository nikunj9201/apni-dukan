package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.entity.Order;
import com.apnidukan.apnidukan.entity.OrderStatusHistory;
import com.apnidukan.apnidukan.entity.Payment;
import com.apnidukan.apnidukan.entity.PaymentSettlement;
import com.apnidukan.apnidukan.entity.PaymentTransaction;
import com.apnidukan.apnidukan.entity.PaymentWebhookEvent;
import com.apnidukan.apnidukan.entity.PlatformCommission;
import com.apnidukan.apnidukan.entity.OrderItem;
import com.apnidukan.apnidukan.entity.Product;
import com.apnidukan.apnidukan.entity.Shop;
import com.apnidukan.apnidukan.entity.ShopCategory;
import com.apnidukan.apnidukan.entity.Shopkeeper;
import com.apnidukan.apnidukan.entity.User;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.payment.CashfreePaymentGatewayProvider;
import com.apnidukan.apnidukan.payment.GatewayRefundResponse;
import com.apnidukan.apnidukan.repository.OrderItemRepository;
import com.apnidukan.apnidukan.repository.OrderStatusHistoryRepository;
import com.apnidukan.apnidukan.repository.PaymentRepository;
import com.apnidukan.apnidukan.repository.PaymentSettlementRepository;
import com.apnidukan.apnidukan.repository.PaymentTransactionRepository;
import com.apnidukan.apnidukan.repository.PaymentWebhookEventRepository;
import com.apnidukan.apnidukan.repository.PlatformCommissionRepository;
import com.apnidukan.apnidukan.repository.ShopkeeperRepository;
import com.apnidukan.apnidukan.service.InventoryService;
import com.apnidukan.apnidukan.service.PaymentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTests {
    private static final String WEBHOOK_SECRET = "test-webhook-secret";

    @Mock private PaymentRepository paymentRepository;
    @Mock private PaymentTransactionRepository transactionRepository;
    @Mock private PaymentSettlementRepository settlementRepository;
    @Mock private PlatformCommissionRepository commissionRepository;
    @Mock private PaymentWebhookEventRepository webhookRepository;
    @Mock private OrderItemRepository orderItemRepository;
    @Mock private OrderStatusHistoryRepository historyRepository;
    @Mock private ShopkeeperRepository shopkeeperRepository;
    @Mock private CashfreePaymentGatewayProvider cashfree;
    @Mock private InventoryService inventoryService;

    private PaymentService service;

    @BeforeEach
    void setUp() {
        service = new PaymentService(paymentRepository, transactionRepository, settlementRepository,
                commissionRepository, webhookRepository, orderItemRepository, historyRepository,
                shopkeeperRepository, cashfree, inventoryService, new ObjectMapper(), WEBHOOK_SECRET, true);
    }

    @Test
    void calculatesFivePercentCommissionWithCurrencyRounding() {
        assertEquals(new BigDecimal("1.00"), PaymentService.commissionFor(new BigDecimal("20.00")));
        assertEquals(new BigDecimal("0.01"), PaymentService.commissionFor(new BigDecimal("0.10")));
    }

    @Test
    void acceptsValidCashfreeSignatureAndRecordsSuccessfulPayment() throws Exception {
        Payment payment = payment();
        String rawBody = """
                {"type":"PAYMENT_SUCCESS_WEBHOOK","data":{"order":{"order_id":"cf_order_1"},
                "payment":{"cf_payment_id":"cf_payment_1","payment_status":"SUCCESS","payment_amount":20.00}}}
                """;
        String timestamp = "1730000000";
        String signature = signature(timestamp, rawBody);
        PaymentWebhookEvent webhookEvent = new PaymentWebhookEvent();
        when(paymentRepository.findByGatewayAndGatewayOrderId("CASHFREE", "cf_order_1"))
                .thenReturn(Optional.of(payment));
        when(webhookRepository.claimCashfreeEvent(
                "payment-cf_payment_1-SUCCESS", "PAYMENT_SUCCESS_WEBHOOK", 9L)).thenReturn(true);
        when(webhookRepository.findCashfreeEvent("payment-cf_payment_1-SUCCESS"))
                .thenReturn(Optional.of(webhookEvent));
        when(transactionRepository.save(any(PaymentTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(commissionRepository.findByPayment_Id(9L)).thenReturn(Optional.empty());
        when(commissionRepository.save(any(PlatformCommission.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(settlementRepository.findByPayment_Id(9L)).thenReturn(Optional.empty());
        when(settlementRepository.save(any(PaymentSettlement.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(historyRepository.save(any(OrderStatusHistory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.acceptCashfreeWebhook(timestamp, signature, rawBody);

        assertEquals("CAPTURED", payment.getPaymentStatus());
        assertEquals("PAID", payment.getOrder().getPaymentStatus());
        assertEquals("PENDING", payment.getOrder().getOrderStatus());
        assertEquals(new BigDecimal("1.00"), payment.getOrder().getPlatformCommission());
        assertEquals(new BigDecimal("19.00"), payment.getShopkeeperPayableAmount());
        verify(webhookRepository).markProcessed("payment-cf_payment_1-SUCCESS",
                webhookEvent, "PROCESSED", 9L);
    }

    @Test
    void rejectsWebhookWithInvalidSignatureBeforeLookingUpPayment() {
        String rawBody = "{\"type\":\"PAYMENT_SUCCESS_WEBHOOK\"}";

        ApiException error = assertThrows(ApiException.class,
                () -> service.acceptCashfreeWebhook("123", "invalid", rawBody));

        assertEquals("INVALID_WEBHOOK_SIGNATURE", error.getCode());
        verify(paymentRepository, never()).findByGatewayAndGatewayOrderId(any(), any());
    }

    @Test
    void duplicateWebhookEventDoesNotCreateAnotherCapture() throws Exception {
        Payment payment = payment();
        String rawBody = """
                {"type":"PAYMENT_SUCCESS_WEBHOOK","data":{"order":{"order_id":"cf_order_1"},
                "payment":{"cf_payment_id":"cf_payment_1","payment_status":"SUCCESS","payment_amount":20.00}}}
                """;
        String timestamp = "1730000000";
        when(paymentRepository.findByGatewayAndGatewayOrderId("CASHFREE", "cf_order_1"))
                .thenReturn(Optional.of(payment));
        when(webhookRepository.claimCashfreeEvent(
                "payment-cf_payment_1-SUCCESS", "PAYMENT_SUCCESS_WEBHOOK", 9L)).thenReturn(false);

        service.acceptCashfreeWebhook(timestamp, signature(timestamp, rawBody), rawBody);

        verify(transactionRepository, never()).save(any(PaymentTransaction.class));
        assertEquals("PENDING", payment.getPaymentStatus());
    }

    @Test
    void rejectsSuccessfulWebhookWhenPaymentAmountDiffersFromOrder() throws Exception {
        Payment payment = payment();
        String rawBody = """
                {"type":"PAYMENT_SUCCESS_WEBHOOK","data":{"order":{"order_id":"cf_order_1"},
                "payment":{"cf_payment_id":"cf_payment_1","payment_status":"SUCCESS","payment_amount":19.99}}}
                """;
        String timestamp = "1730000000";
        when(paymentRepository.findByGatewayAndGatewayOrderId("CASHFREE", "cf_order_1"))
                .thenReturn(Optional.of(payment));
        when(webhookRepository.claimCashfreeEvent(
                "payment-cf_payment_1-SUCCESS", "PAYMENT_SUCCESS_WEBHOOK", 9L)).thenReturn(true);
        when(webhookRepository.findCashfreeEvent("payment-cf_payment_1-SUCCESS"))
                .thenReturn(Optional.of(new PaymentWebhookEvent()));

        ApiException error = assertThrows(ApiException.class,
                () -> service.acceptCashfreeWebhook(timestamp, signature(timestamp, rawBody), rawBody));

        assertEquals("PAYMENT_AMOUNT_MISMATCH", error.getCode());
        verify(transactionRepository, never()).save(any(PaymentTransaction.class));
    }

    @Test
    void failedPaymentWebhookCancelsUnpaidOrderAndRestoresReservedStock() throws Exception {
        Payment payment = payment();
        String rawBody = """
                {"type":"PAYMENT_FAILED_WEBHOOK","data":{"order":{"order_id":"cf_order_1"},
                "payment":{"cf_payment_id":"cf_payment_failed","payment_status":"FAILED","payment_amount":20.00}}}
                """;
        String timestamp = "1730000000";
        PaymentWebhookEvent event = new PaymentWebhookEvent();
        when(paymentRepository.findByGatewayAndGatewayOrderId("CASHFREE", "cf_order_1"))
                .thenReturn(Optional.of(payment));
        when(webhookRepository.claimCashfreeEvent(
                "payment-cf_payment_failed-FAILED", "PAYMENT_FAILED_WEBHOOK", 9L)).thenReturn(true);
        when(webhookRepository.findCashfreeEvent("payment-cf_payment_failed-FAILED"))
                .thenReturn(Optional.of(event));
        when(transactionRepository.save(any(PaymentTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        OrderItem item = new OrderItem();
        Product product = new Product();
        product.setId(11L);
        item.setProduct(product);
        item.setQuantity(2);
        when(orderItemRepository.findAllByOrder_IdOrderByIdAsc(8L)).thenReturn(java.util.List.of(item));
        when(historyRepository.save(any(OrderStatusHistory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.acceptCashfreeWebhook(timestamp, signature(timestamp, rawBody), rawBody);

        assertEquals("FAILED", payment.getPaymentStatus());
        assertEquals("CANCELLED", payment.getOrder().getOrderStatus());
        verify(inventoryService).restoreOrderStock(java.util.Map.of(11L, 2), 8L,
                "Online payment failed");
        verify(webhookRepository).markProcessed(
                "payment-cf_payment_failed-FAILED", event, "PROCESSED", 9L);
    }

    @Test
    void recordsLateCaptureAfterOrderCancellationForManualRefundReview() throws Exception {
        Payment payment = payment();
        payment.setPaymentStatus("FAILED");
        payment.getOrder().setOrderStatus("CANCELLED");
        String rawBody = """
                {"type":"PAYMENT_SUCCESS_WEBHOOK","data":{"order":{"order_id":"cf_order_1"},
                "payment":{"cf_payment_id":"cf_payment_late","payment_status":"SUCCESS","payment_amount":20.00}}}
                """;
        String timestamp = "1730000000";
        PaymentWebhookEvent event = new PaymentWebhookEvent();
        when(paymentRepository.findByGatewayAndGatewayOrderId("CASHFREE", "cf_order_1"))
                .thenReturn(Optional.of(payment));
        when(webhookRepository.claimCashfreeEvent(
                "payment-cf_payment_late-SUCCESS", "PAYMENT_SUCCESS_WEBHOOK", 9L)).thenReturn(true);
        when(webhookRepository.findCashfreeEvent("payment-cf_payment_late-SUCCESS"))
                .thenReturn(Optional.of(event));
        when(transactionRepository.save(any(PaymentTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.acceptCashfreeWebhook(timestamp, signature(timestamp, rawBody), rawBody);

        assertEquals("LATE_CAPTURE_REVIEW", payment.getPaymentStatus());
        assertEquals("PAID_AFTER_CANCEL", payment.getOrder().getPaymentStatus());
        assertEquals(new BigDecimal("0.00"), payment.getShopkeeperPayableAmount());
        verify(webhookRepository).markProcessed("payment-cf_payment_late-SUCCESS",
                event, "PROCESSED", 9L);
    }

    @Test
    void successfulRefundAdjustsCommissionAndLeavesSettlementPending() {
        Payment payment = payment();
        payment.setPaymentStatus("CAPTURED");
        payment.setShopkeeperPayableAmount(new BigDecimal("19.00"));
        PlatformCommission commission = new PlatformCommission();
        commission.setCommissionRate(new BigDecimal("0.0500"));
        commission.setEligibleAmount(new BigDecimal("20.00"));
        commission.setCommissionAmount(new BigDecimal("1.00"));
        commission.setCommissionStatus("EARNED");
        PaymentSettlement settlement = new PaymentSettlement();
        settlement.setGrossAmount(new BigDecimal("20.00"));
        settlement.setCommissionAmount(new BigDecimal("1.00"));
        settlement.setNetAmount(new BigDecimal("19.00"));
        settlement.setSettlementStatus("PENDING");
        when(paymentRepository.findLockedById(9L)).thenReturn(Optional.of(payment));
        when(transactionRepository.save(any(PaymentTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(cashfree.createRefund(any(), any(), any(), any()))
                .thenReturn(new GatewayRefundResponse("rf_1", "SUCCESS"));
        when(commissionRepository.findByPayment_Id(9L)).thenReturn(Optional.of(commission));
        when(settlementRepository.findByPayment_Id(9L)).thenReturn(Optional.of(settlement));
        when(transactionRepository.findAllByPayment_IdOrderByCreatedAtAscIdAsc(9L))
                .thenReturn(java.util.List.of());

        service.refund(9L, new BigDecimal("5.00"), "Items unavailable");
        service.refund(9L, new BigDecimal("5.00"), "More items unavailable");

        assertEquals(new BigDecimal("10.00"), payment.getRefundAmount());
        assertEquals("PARTIALLY_REFUNDED", payment.getPaymentStatus());
        assertEquals(new BigDecimal("0.50"), commission.getCommissionAmount());
        assertEquals(new BigDecimal("9.50"), payment.getShopkeeperPayableAmount());
        assertEquals("PENDING", settlement.getSettlementStatus());
        assertEquals(new BigDecimal("9.50"), settlement.getNetAmount());
    }

    private Payment payment() {
        User user = new User();
        user.setId(5L);
        user.setEmail("owner@example.test");
        Shopkeeper shopkeeper = new Shopkeeper();
        shopkeeper.setUser(user);
        ShopCategory category = new ShopCategory();
        category.setActive(true);
        Shop shop = new Shop();
        shop.setId(6L);
        shop.setShopName("Local Shop");
        shop.setCategory(category);
        shop.setShopkeeper(shopkeeper);
        Order order = new Order();
        order.setId(8L);
        order.setOrderNumber("AD-1");
        order.setShop(shop);
        order.setSubtotal(new BigDecimal("20.00"));
        order.setDiscountAmount(BigDecimal.ZERO);
        order.setTotalAmount(new BigDecimal("20.00"));
        order.setOrderStatus("PENDING_PAYMENT");
        order.setPaymentStatus("PENDING");
        Payment payment = new Payment();
        payment.setId(9L);
        payment.setOrder(order);
        payment.setGateway("CASHFREE");
        payment.setGatewayOrderId("cf_order_1");
        payment.setAmount(new BigDecimal("20.00"));
        payment.setGatewayChargeAmount(BigDecimal.ZERO);
        payment.setRefundAmount(BigDecimal.ZERO);
        payment.setShopkeeperPayableAmount(BigDecimal.ZERO);
        payment.setPaymentStatus("PENDING");
        return payment;
    }

    private String signature(String timestamp, String body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(WEBHOOK_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return Base64.getEncoder().encodeToString(mac.doFinal((timestamp + body)
                .getBytes(StandardCharsets.UTF_8)));
    }
}
