package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.dto.response.AdminAuditLogResponse;
import com.apnidukan.apnidukan.dto.response.AdminDashboardResponse;
import com.apnidukan.apnidukan.dto.response.AdminFinancialRecordResponse;
import com.apnidukan.apnidukan.dto.response.AdminOrderDetailResponse;
import com.apnidukan.apnidukan.dto.response.AdminOrderResponse;
import com.apnidukan.apnidukan.dto.response.AdminShopPerformanceResponse;
import com.apnidukan.apnidukan.dto.response.AdminUserResponse;
import com.apnidukan.apnidukan.dto.response.OrderItemResponse;
import com.apnidukan.apnidukan.entity.AuditLog;
import com.apnidukan.apnidukan.entity.Order;
import com.apnidukan.apnidukan.entity.Payment;
import com.apnidukan.apnidukan.entity.PaymentSettlement;
import com.apnidukan.apnidukan.entity.PaymentTransaction;
import com.apnidukan.apnidukan.entity.PlatformCommission;
import com.apnidukan.apnidukan.entity.Shop;
import com.apnidukan.apnidukan.entity.SubscriptionPayment;
import com.apnidukan.apnidukan.entity.User;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.repository.AdminMetricsRepository;
import com.apnidukan.apnidukan.repository.AuditLogRepository;
import com.apnidukan.apnidukan.repository.CustomerProfileRepository;
import com.apnidukan.apnidukan.repository.OrderItemRepository;
import com.apnidukan.apnidukan.repository.OrderRepository;
import com.apnidukan.apnidukan.repository.PaymentRepository;
import com.apnidukan.apnidukan.repository.PaymentSettlementRepository;
import com.apnidukan.apnidukan.repository.PaymentTransactionRepository;
import com.apnidukan.apnidukan.repository.PlatformCommissionRepository;
import com.apnidukan.apnidukan.repository.ProductRepository;
import com.apnidukan.apnidukan.repository.RefreshTokenRepository;
import com.apnidukan.apnidukan.repository.ShopRepository;
import com.apnidukan.apnidukan.repository.ShopkeeperRepository;
import com.apnidukan.apnidukan.repository.SubscriptionPaymentRepository;
import com.apnidukan.apnidukan.repository.UserRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;

@Service
public class AdminOperationsService {
    private final AdminMetricsRepository metrics;
    private final CustomerProfileRepository customers;
    private final ShopkeeperRepository shopkeepers;
    private final ShopRepository shops;
    private final ProductRepository products;
    private final OrderRepository orders;
    private final OrderItemRepository orderItems;
    private final UserRepository users;
    private final PaymentRepository payments;
    private final PaymentTransactionRepository transactions;
    private final PlatformCommissionRepository commissions;
    private final PaymentSettlementRepository settlements;
    private final SubscriptionPaymentRepository subscriptionPayments;
    private final AuditLogRepository auditLogs;
    private final RefreshTokenRepository refreshTokens;
    private final ObjectMapper objectMapper;

    public AdminOperationsService(AdminMetricsRepository metrics, CustomerProfileRepository customers,
                                  ShopkeeperRepository shopkeepers, ShopRepository shops,
                                  ProductRepository products, OrderRepository orders,
                                  OrderItemRepository orderItems, UserRepository users,
                                  PaymentRepository payments, PaymentTransactionRepository transactions,
                                  PlatformCommissionRepository commissions, PaymentSettlementRepository settlements,
                                  SubscriptionPaymentRepository subscriptionPayments,
                                  AuditLogRepository auditLogs, RefreshTokenRepository refreshTokens,
                                  ObjectMapper objectMapper) {
        this.metrics = metrics;
        this.customers = customers;
        this.shopkeepers = shopkeepers;
        this.shops = shops;
        this.products = products;
        this.orders = orders;
        this.orderItems = orderItems;
        this.users = users;
        this.payments = payments;
        this.transactions = transactions;
        this.commissions = commissions;
        this.settlements = settlements;
        this.subscriptionPayments = subscriptionPayments;
        this.auditLogs = auditLogs;
        this.refreshTokens = refreshTokens;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public AdminDashboardResponse dashboard() {
        return new AdminDashboardResponse(metrics.countUsersByRole("CUSTOMER"),
                metrics.countUsersByRole("SHOPKEEPER"), shops.count(),
                shops.countByApprovalStatus("PENDING"), shops.countByApprovalStatus("APPROVED"),
                shops.countByApprovalStatus("SUSPENDED"), products.countByIdIsNotNull(),
                orders.countAllOrders(), zero(metrics.totalCapturedOrderRevenue()),
                zero(metrics.totalPlatformCommission()), zero(metrics.totalSubscriptionRevenue()),
                auditLogs.findAllByOrderByCreatedAtDesc(PageRequest.of(0, 5)).getContent().stream()
                        .map(this::auditResponse).toList());
    }

    @Transactional(readOnly = true)
    public Page<AdminUserResponse> users(String role, String status, int page, int size) {
        validatePage(page, size);
        String normalizedRole = normalizeRole(role);
        Page<User> rows = status == null || status.isBlank()
                ? users.findAllByRoles_RoleNameOrderByCreatedAtDesc(normalizedRole, PageRequest.of(page, size))
                : users.findAllByRoles_RoleNameAndAccountStatusOrderByCreatedAtDesc(
                        normalizedRole, status.trim().toUpperCase(), PageRequest.of(page, size));
        return rows.map(this::userResponse);
    }

    @Transactional(readOnly = true)
    public AdminUserResponse user(Long userId) {
        return userResponse(users.findWithRolesById(userId).orElseThrow(this::userNotFound));
    }

    @Transactional
    public AdminUserResponse changeUserStatus(Long adminId, Long targetId, boolean active) {
        User user = users.findLockedById(targetId).orElseThrow(this::userNotFound);
        if (user.getRoles().stream().anyMatch(role -> "ADMIN".equals(role.getRoleName()))) {
            throw new ApiException(HttpStatus.CONFLICT, "ADMIN_ACCOUNT_PROTECTED",
                    "Admin accounts cannot be suspended through this endpoint");
        }
        String previous = user.getAccountStatus();
        user.setAccountStatus(active ? "ACTIVE" : "SUSPENDED");
        if (!active) {
            refreshTokens.revokeAllForUser(targetId);
        }
        recordAudit(adminId, active ? "USER_REACTIVATED" : "USER_SUSPENDED",
                "USER", targetId, Map.of("accountStatus", previous),
                Map.of("accountStatus", user.getAccountStatus()));
        return userResponse(user);
    }

    @Transactional(readOnly = true)
    public Page<AdminAuditLogResponse> userActivity(Long userId, int page, int size) {
        validatePage(page, size);
        return auditLogs.findAllByEntityTypeAndEntityIdOrderByCreatedAtDesc(
                        "USER", userId, PageRequest.of(page, size))
                .map(this::auditResponse);
    }

    @Transactional(readOnly = true)
    public Page<AdminOrderResponse> searchOrders(String orderNumber, Long shopId, String status,
                                                LocalDateTime from, LocalDateTime to, int page, int size) {
        validatePage(page, size);
        if (from != null && to != null && !from.isBefore(to)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE",
                    "from must be earlier than to");
        }
        return orders.adminSearch(blankToNull(orderNumber), shopId, blankToNull(status), from, to,
                PageRequest.of(page, size)).map(this::orderResponse);
    }

    @Transactional(readOnly = true)
    public AdminOrderDetailResponse order(Long orderId) {
        Order order = orders.findById(orderId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found"));
        var items = orderItems.findAllByOrder_IdOrderByIdAsc(orderId).stream()
                .map(item -> new OrderItemResponse(item.getId(),
                        item.getProduct() == null ? null : item.getProduct().getId(),
                        item.getProductName(), item.getProductSku(), item.getQuantity(),
                        item.getUnitPrice(), item.getTotalPrice())).toList();
        return new AdminOrderDetailResponse(order.getId(), order.getOrderNumber(), order.getShop().getId(),
                order.getShop().getShopName(), order.getCustomer().getId(),
                order.getCustomer().getUser().getFullName(), order.getCustomer().getUser().getEmail(),
                order.getOrderStatus(), order.getPaymentMethod(), order.getPaymentStatus(),
                order.getSubtotal(), order.getDiscountAmount(), order.getDeliveryCharge(),
                order.getTotalAmount(), items, order.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public AdminShopPerformanceResponse shopPerformance(Long shopId) {
        Shop shop = shops.findDetailedById(shopId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "SHOP_NOT_FOUND", "Shop not found"));
        return new AdminShopPerformanceResponse(shopId, shop.getShopName(), orders.countShopOrders(shopId),
                products.countByShop_Id(shopId), zero(orders.sumShopRevenue(shopId)));
    }

    @Transactional(readOnly = true)
    public Page<AdminFinancialRecordResponse> payments(int page, int size) {
        return page(payments.findAllByOrderByCreatedAtDesc(pageRequest(page, size)), item ->
                new AdminFinancialRecordResponse(item.getId(), item.getOrder().getId(),
                        item.getGatewayOrderId(), "PAYMENT", item.getPaymentStatus(), item.getAmount(),
                        item.getCreatedAt()));
    }

    @Transactional(readOnly = true)
    public Page<AdminFinancialRecordResponse> refunds(int page, int size) {
        return page(transactions.findAllByTransactionTypeOrderByCreatedAtDesc(
                "REFUND", pageRequest(page, size)), item -> financialTransaction(item, "REFUND"));
    }

    @Transactional(readOnly = true)
    public Page<AdminFinancialRecordResponse> commissions(int page, int size) {
        return page(commissions.findAllByOrderByCreatedAtDesc(pageRequest(page, size)), item ->
                new AdminFinancialRecordResponse(item.getId(), item.getOrder().getId(),
                        item.getPayment().getGatewayOrderId(), "COMMISSION", item.getCommissionStatus(),
                        item.getCommissionAmount(), item.getCreatedAt()));
    }

    @Transactional(readOnly = true)
    public Page<AdminFinancialRecordResponse> settlements(int page, int size) {
        return page(settlements.findAllByOrderByCreatedAtDesc(pageRequest(page, size)), item ->
                new AdminFinancialRecordResponse(item.getId(), item.getPayment().getOrder().getId(),
                        item.getGatewaySettlementId(), "SETTLEMENT", item.getSettlementStatus(),
                        item.getNetAmount(), item.getCreatedAt()));
    }

    @Transactional(readOnly = true)
    public Page<AdminFinancialRecordResponse> subscriptionPayments(int page, int size) {
        return page(subscriptionPayments.findAllByOrderByCreatedAtDesc(pageRequest(page, size)), item ->
                new AdminFinancialRecordResponse(item.getId(), null, item.getGatewayOrderId(),
                        "SUBSCRIPTION_PAYMENT", item.getPaymentStatus(), item.getAmount(), item.getCreatedAt()));
    }

    @Transactional(readOnly = true)
    public Page<AdminAuditLogResponse> auditLogs(int page, int size) {
        validatePage(page, size);
        return auditLogs.findAllByOrderByCreatedAtDesc(PageRequest.of(page, size)).map(this::auditResponse);
    }

    private AdminFinancialRecordResponse financialTransaction(PaymentTransaction transaction, String type) {
        return new AdminFinancialRecordResponse(transaction.getId(), transaction.getPayment().getOrder().getId(),
                transaction.getGatewayReference(), type, transaction.getTransactionStatus(),
                transaction.getAmount(), transaction.getCreatedAt());
    }

    private AdminOrderResponse orderResponse(Order order) {
        return new AdminOrderResponse(order.getId(), order.getOrderNumber(), order.getShop().getId(),
                order.getShop().getShopName(), order.getCustomer().getId(),
                order.getCustomer().getUser().getFullName(), order.getOrderStatus(),
                order.getPaymentStatus(), order.getTotalAmount(), order.getCreatedAt());
    }

    private AdminUserResponse userResponse(User user) {
        Set<String> roles = user.getRoles().stream().map(role -> role.getRoleName())
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        return new AdminUserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getMobileNumber(),
                user.getAccountStatus(), user.isEmailVerified(), roles, user.getCreatedAt());
    }

    private AdminAuditLogResponse auditResponse(AuditLog log) {
        return new AdminAuditLogResponse(log.getId(), log.getActor() == null ? null : log.getActor().getId(),
                log.getActor() == null ? null : log.getActor().getEmail(), log.getAction(),
                log.getEntityType(), log.getEntityId(), log.getOldValues(), log.getNewValues(), log.getCreatedAt());
    }

    private void recordAudit(Long adminId, String action, String entityType, Long entityId,
                             Map<String, Object> oldValues, Map<String, Object> newValues) {
        AuditLog log = new AuditLog();
        log.setActor(users.findById(adminId).orElseThrow(this::userNotFound));
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        try {
            log.setOldValues(objectMapper.writeValueAsString(oldValues));
            log.setNewValues(objectMapper.writeValueAsString(newValues));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize admin audit data", exception);
        }
        auditLogs.save(log);
    }

    private String normalizeRole(String role) {
        if (role == null || role.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ROLE_REQUIRED", "role must be CUSTOMER or SHOPKEEPER");
        }
        String value = role.trim().toUpperCase();
        if (!Set.of("CUSTOMER", "SHOPKEEPER").contains(value)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ROLE", "role must be CUSTOMER or SHOPKEEPER");
        }
        return value;
    }

    private PageRequest pageRequest(int page, int size) {
        validatePage(page, size);
        return PageRequest.of(page, size);
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PAGE",
                    "page must be non-negative and size must be between 1 and 100");
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private BigDecimal zero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private ApiException userNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User not found");
    }

    private <T, R> Page<R> page(Page<T> source, java.util.function.Function<T, R> mapper) {
        return source.map(mapper);
    }
}
