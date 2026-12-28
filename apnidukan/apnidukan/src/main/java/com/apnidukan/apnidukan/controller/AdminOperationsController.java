package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.response.AdminAuditLogResponse;
import com.apnidukan.apnidukan.dto.response.AdminDashboardResponse;
import com.apnidukan.apnidukan.dto.response.AdminFinancialRecordResponse;
import com.apnidukan.apnidukan.dto.response.AdminOrderDetailResponse;
import com.apnidukan.apnidukan.dto.response.AdminOrderResponse;
import com.apnidukan.apnidukan.dto.response.AdminShopPerformanceResponse;
import com.apnidukan.apnidukan.dto.response.AdminUserResponse;
import com.apnidukan.apnidukan.service.AdminOperationsService;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.apnidukan.apnidukan.security.UserPrincipal;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

@RestController
@Validated
@PreAuthorize("hasRole('ADMIN')")
@RequestMapping("/api/v1/admin")
public class AdminOperationsController {
    private final AdminOperationsService adminService;

    public AdminOperationsController(AdminOperationsService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/dashboard")
    public AdminDashboardResponse dashboard() {
        return adminService.dashboard();
    }

    @GetMapping("/customers")
    public Page<AdminUserResponse> customers(
            @RequestParam(required = false)
            @Pattern(regexp = "ACTIVE|INACTIVE|SUSPENDED|PENDING_VERIFICATION|DELETION_REQUESTED")
            String status,
            @RequestParam(defaultValue = "0") @PositiveOrZero int page,
            @RequestParam(defaultValue = "20") @Positive int size) {
        return adminService.users("CUSTOMER", status, page, size);
    }

    @GetMapping("/shopkeepers")
    public Page<AdminUserResponse> shopkeepers(
            @RequestParam(required = false)
            @Pattern(regexp = "ACTIVE|INACTIVE|SUSPENDED|PENDING_VERIFICATION|DELETION_REQUESTED")
            String status,
            @RequestParam(defaultValue = "0") @PositiveOrZero int page,
            @RequestParam(defaultValue = "20") @Positive int size) {
        return adminService.users("SHOPKEEPER", status, page, size);
    }

    @GetMapping("/users/{userId}")
    public AdminUserResponse user(@PathVariable @Positive Long userId) {
        return adminService.user(userId);
    }

    @PatchMapping("/users/{userId}/suspend")
    public AdminUserResponse suspendUser(@AuthenticationPrincipal UserPrincipal principal,
                                         @PathVariable @Positive Long userId) {
        return adminService.changeUserStatus(principal.id(), userId, false);
    }

    @PatchMapping("/users/{userId}/reactivate")
    public AdminUserResponse reactivateUser(@AuthenticationPrincipal UserPrincipal principal,
                                            @PathVariable @Positive Long userId) {
        return adminService.changeUserStatus(principal.id(), userId, true);
    }

    @GetMapping("/users/{userId}/activity")
    public Page<AdminAuditLogResponse> userActivity(@PathVariable @Positive Long userId,
                                                    @RequestParam(defaultValue = "0") @PositiveOrZero int page,
                                                    @RequestParam(defaultValue = "20") @Positive int size) {
        return adminService.userActivity(userId, page, size);
    }

    @GetMapping("/orders")
    public Page<AdminOrderResponse> orders(
            @RequestParam(required = false) String orderNumber,
            @RequestParam(required = false) @Positive Long shopId,
            @RequestParam(required = false)
            @Pattern(regexp = "PENDING_PAYMENT|PENDING|PLACED|ACCEPTED|REJECTED|PROCESSING|PREPARING|READY_FOR_PICKUP|READY|OUT_FOR_DELIVERY|DELIVERED|CANCELLED|REFUND_PENDING|REFUNDED")
            String status,
            @RequestParam(required = false) LocalDateTime from,
            @RequestParam(required = false) LocalDateTime to,
            @RequestParam(defaultValue = "0") @PositiveOrZero int page,
            @RequestParam(defaultValue = "20") @Positive int size) {
        return adminService.searchOrders(orderNumber, shopId, status, from, to, page, size);
    }

    @GetMapping("/orders/{orderId}")
    public AdminOrderDetailResponse order(@PathVariable @Positive Long orderId) {
        return adminService.order(orderId);
    }

    @GetMapping(value = "/orders.csv", produces = "text/csv")
    public ResponseEntity<String> ordersCsv(
            @RequestParam(required = false) String orderNumber,
            @RequestParam(required = false) @Positive Long shopId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) LocalDateTime from,
            @RequestParam(required = false) LocalDateTime to,
            @RequestParam(defaultValue = "0") @PositiveOrZero int page,
            @RequestParam(defaultValue = "100") @Positive int size) {
        Page<AdminOrderResponse> result = adminService.searchOrders(
                orderNumber, shopId, status, from, to, page, size);
        String header = "orderId,orderNumber,shopId,shopName,customerId,customerName,status,paymentStatus,total,createdAt\n";
        String rows = result.getContent().stream().map(row -> csv(row.orderId()) + ","
                        + csv(row.orderNumber()) + "," + csv(row.shopId()) + "," + csv(row.shopName()) + ","
                        + csv(row.customerId()) + "," + csv(row.customerName()) + "," + csv(row.orderStatus()) + ","
                        + csv(row.paymentStatus()) + "," + csv(row.totalAmount()) + "," + csv(row.createdAt()))
                .collect(Collectors.joining("\n"));
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=apni-dukan-orders.csv")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(header + rows + (rows.isEmpty() ? "" : "\n"));
    }

    @GetMapping("/shops/{shopId}/performance")
    public AdminShopPerformanceResponse shopPerformance(@PathVariable @Positive Long shopId) {
        return adminService.shopPerformance(shopId);
    }

    @GetMapping("/payments")
    public Page<AdminFinancialRecordResponse> payments(@RequestParam(defaultValue = "0") @PositiveOrZero int page,
                                                       @RequestParam(defaultValue = "20") @Positive int size) {
        return adminService.payments(page, size);
    }

    @GetMapping("/refunds")
    public Page<AdminFinancialRecordResponse> refunds(@RequestParam(defaultValue = "0") @PositiveOrZero int page,
                                                      @RequestParam(defaultValue = "20") @Positive int size) {
        return adminService.refunds(page, size);
    }

    @GetMapping("/commissions")
    public Page<AdminFinancialRecordResponse> commissions(
            @RequestParam(defaultValue = "0") @PositiveOrZero int page,
            @RequestParam(defaultValue = "20") @Positive int size) {
        return adminService.commissions(page, size);
    }

    @GetMapping("/settlements")
    public Page<AdminFinancialRecordResponse> settlements(
            @RequestParam(defaultValue = "0") @PositiveOrZero int page,
            @RequestParam(defaultValue = "20") @Positive int size) {
        return adminService.settlements(page, size);
    }

    @GetMapping("/subscription-payments")
    public Page<AdminFinancialRecordResponse> subscriptionPayments(
            @RequestParam(defaultValue = "0") @PositiveOrZero int page,
            @RequestParam(defaultValue = "20") @Positive int size) {
        return adminService.subscriptionPayments(page, size);
    }

    @GetMapping("/audit-logs")
    public Page<AdminAuditLogResponse> auditLogs(@RequestParam(defaultValue = "0") @PositiveOrZero int page,
                                                 @RequestParam(defaultValue = "20") @Positive int size) {
        return adminService.auditLogs(page, size);
    }

    private String csv(Object value) {
        if (value == null) {
            return "";
        }
        String raw = value.toString();
        if (!raw.isEmpty() && "=+-@".indexOf(raw.charAt(0)) >= 0) {
            raw = "'" + raw;
        }
        String safe = raw.replace("\"", "\"\"");
        return "\"" + safe + "\"";
    }
}
