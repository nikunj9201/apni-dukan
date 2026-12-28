package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.controller.AdminOperationsController;
import com.apnidukan.apnidukan.controller.AdminCouponController;
import com.apnidukan.apnidukan.dto.response.AdminAuditLogResponse;
import com.apnidukan.apnidukan.entity.AuditLog;
import com.apnidukan.apnidukan.entity.Role;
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
import com.apnidukan.apnidukan.service.AdminOperationsService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminOperationsServiceTests {
    @Mock private AdminMetricsRepository metrics;
    @Mock private CustomerProfileRepository customers;
    @Mock private ShopkeeperRepository shopkeepers;
    @Mock private ShopRepository shops;
    @Mock private ProductRepository products;
    @Mock private OrderRepository orders;
    @Mock private OrderItemRepository orderItems;
    @Mock private UserRepository users;
    @Mock private PaymentRepository payments;
    @Mock private PaymentTransactionRepository transactions;
    @Mock private PlatformCommissionRepository commissions;
    @Mock private PaymentSettlementRepository settlements;
    @Mock private SubscriptionPaymentRepository subscriptionPayments;
    @Mock private AuditLogRepository auditLogs;
    @Mock private RefreshTokenRepository refreshTokens;

    private AdminOperationsService service;

    @BeforeEach
    void setUp() {
        service = new AdminOperationsService(metrics, customers, shopkeepers, shops, products, orders,
                orderItems, users, payments, transactions, commissions, settlements,
                subscriptionPayments, auditLogs, refreshTokens, new ObjectMapper());
    }

    @Test
    void calculatesDashboardFromCapturedPaymentAndCommissionAggregates() {
        when(metrics.countUsersByRole("CUSTOMER")).thenReturn(15L);
        when(metrics.countUsersByRole("SHOPKEEPER")).thenReturn(5L);
        when(shops.count()).thenReturn(7L);
        when(shops.countByApprovalStatus("PENDING")).thenReturn(2L);
        when(shops.countByApprovalStatus("APPROVED")).thenReturn(4L);
        when(shops.countByApprovalStatus("SUSPENDED")).thenReturn(1L);
        when(products.countByIdIsNotNull()).thenReturn(80L);
        when(orders.countAllOrders()).thenReturn(31L);
        when(metrics.totalCapturedOrderRevenue()).thenReturn(new BigDecimal("1250.00"));
        when(metrics.totalPlatformCommission()).thenReturn(new BigDecimal("62.50"));
        when(metrics.totalSubscriptionRevenue()).thenReturn(new BigDecimal("499.00"));
        when(auditLogs.findAllByOrderByCreatedAtDesc(PageRequest.of(0, 5)))
                .thenReturn(Page.empty(PageRequest.of(0, 5)));

        var dashboard = service.dashboard();

        assertEquals(15, dashboard.totalCustomers());
        assertEquals(5, dashboard.totalShopkeepers());
        assertEquals(2, dashboard.pendingShops());
        assertEquals(31, dashboard.totalOrders());
        assertEquals(new BigDecimal("1250.00"), dashboard.totalRevenue());
        assertEquals(new BigDecimal("62.50"), dashboard.platformCommission());
        assertEquals(new BigDecimal("499.00"), dashboard.subscriptionRevenue());
        assertEquals(0, dashboard.recentActivities().size());
    }

    @Test
    void suspendsCustomerAndWritesAdminAudit() {
        User admin = user(1L, "admin@example.test", "ADMIN");
        User customer = user(2L, "customer@example.test", "CUSTOMER");
        when(users.findLockedById(2L)).thenReturn(Optional.of(customer));
        when(users.findById(1L)).thenReturn(Optional.of(admin));
        when(auditLogs.save(any(AuditLog.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.changeUserStatus(1L, 2L, false);

        assertEquals("SUSPENDED", response.accountStatus());
        verify(refreshTokens).revokeAllForUser(2L);
        verify(auditLogs).save(org.mockito.ArgumentMatchers.argThat(log ->
                "USER_SUSPENDED".equals(log.getAction())
                        && "USER".equals(log.getEntityType())
                        && Long.valueOf(2L).equals(log.getEntityId())));
    }

    @Test
    void preventsAdminAccountLockout() {
        when(users.findLockedById(1L)).thenReturn(Optional.of(user(1L, "admin@example.test", "ADMIN")));

        ApiException error = assertThrows(ApiException.class, () -> service.changeUserStatus(1L, 1L, false));

        assertEquals("ADMIN_ACCOUNT_PROTECTED", error.getCode());
        verify(auditLogs, never()).save(any());
    }

    @Test
    void rejectsAdminUserListingForUnsupportedRole() {
        ApiException error = assertThrows(ApiException.class, () -> service.users("ADMIN", null, 0, 20));

        assertEquals("INVALID_ROLE", error.getCode());
        verify(users, never()).findAllByRoles_RoleNameOrderByCreatedAtDesc(any(), any());
    }

    @Test
    void restrictsOperationsControllerToAdmins() {
        assertEquals("hasRole('ADMIN')",
                AdminOperationsController.class.getAnnotation(PreAuthorize.class).value());
        assertEquals("hasRole('ADMIN')",
                AdminCouponController.class.getAnnotation(PreAuthorize.class).value());
    }

    private User user(Long id, String email, String roleName) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setFullName("Test");
        user.setAccountStatus("ACTIVE");
        Role role = new Role();
        role.setRoleName(roleName);
        user.setRoles(Set.of(role));
        return user;
    }
}
