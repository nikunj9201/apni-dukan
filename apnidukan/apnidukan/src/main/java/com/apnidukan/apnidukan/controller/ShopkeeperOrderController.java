package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.request.OrderRejectionRequest;
import com.apnidukan.apnidukan.dto.request.OrderStatusNoteRequest;
import com.apnidukan.apnidukan.dto.request.DeliveryAssignmentRequest;
import com.apnidukan.apnidukan.dto.response.OrderResponse;
import com.apnidukan.apnidukan.dto.response.OrderDeliveryHistoryResponse;
import com.apnidukan.apnidukan.dto.response.OrderStatusHistoryResponse;
import com.apnidukan.apnidukan.security.UserPrincipal;
import com.apnidukan.apnidukan.service.OrderService;
import com.apnidukan.apnidukan.service.PaymentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Validated
@PreAuthorize("hasRole('SHOPKEEPER')")
@RequestMapping("/api/v1/shopkeepers/me/orders")
public class ShopkeeperOrderController {
    private final OrderService orderService;
    private final PaymentService paymentService;

    public ShopkeeperOrderController(OrderService orderService, PaymentService paymentService) {
        this.orderService = orderService;
        this.paymentService = paymentService;
    }

    @GetMapping
    public Page<OrderResponse> listOrders(@AuthenticationPrincipal UserPrincipal principal,
                                          @RequestParam(defaultValue = "0") @PositiveOrZero int page,
                                          @RequestParam(defaultValue = "20") @Positive int size) {
        return orderService.shopkeeperOrders(principal.id(), page, size);
    }

    @GetMapping("/accepted")
    public Page<OrderResponse> acceptedOrders(@AuthenticationPrincipal UserPrincipal principal,
                                              @RequestParam(defaultValue = "0") @PositiveOrZero int page,
                                              @RequestParam(defaultValue = "20") @Positive int size) {
        return orderService.acceptedShopkeeperOrders(principal.id(), page, size);
    }

    @GetMapping("/{orderId}")
    public OrderResponse getOrder(@AuthenticationPrincipal UserPrincipal principal,
                                  @PathVariable @Positive Long orderId) {
        return orderService.shopkeeperOrder(principal.id(), orderId);
    }

    @PostMapping("/{orderId}/accept")
    public OrderResponse accept(@AuthenticationPrincipal UserPrincipal principal,
                                @PathVariable @Positive Long orderId,
                                @Valid @RequestBody(required = false) OrderStatusNoteRequest request) {
        return orderService.accept(principal.id(), orderId, request == null ? null : request.note());
    }

    @PostMapping("/{orderId}/reject")
    public OrderResponse reject(@AuthenticationPrincipal UserPrincipal principal,
                                @PathVariable @Positive Long orderId,
                                @Valid @RequestBody OrderRejectionRequest request) {
        return orderService.reject(principal.id(), orderId, request.reason());
    }

    @PostMapping("/{orderId}/preparing")
    public OrderResponse markPreparing(@AuthenticationPrincipal UserPrincipal principal,
                                       @PathVariable @Positive Long orderId,
                                       @Valid @RequestBody(required = false) OrderStatusNoteRequest request) {
        return orderService.markPreparing(principal.id(), orderId, request == null ? null : request.note());
    }

    @PostMapping("/{orderId}/ready")
    public OrderResponse markReady(@AuthenticationPrincipal UserPrincipal principal,
                                   @PathVariable @Positive Long orderId,
                                   @Valid @RequestBody(required = false) OrderStatusNoteRequest request) {
        return orderService.markReady(principal.id(), orderId, request == null ? null : request.note());
    }

    @PostMapping("/{orderId}/out-for-delivery")
    public OrderResponse markOutForDelivery(@AuthenticationPrincipal UserPrincipal principal,
                                            @PathVariable @Positive Long orderId,
                                            @Valid @RequestBody(required = false) OrderStatusNoteRequest request) {
        return orderService.markOutForDelivery(principal.id(), orderId, request == null ? null : request.note());
    }

    @PatchMapping("/{orderId}/delivery-assignment")
    public OrderResponse assignDeliveryPerson(@AuthenticationPrincipal UserPrincipal principal,
                                              @PathVariable @Positive Long orderId,
                                              @Valid @RequestBody DeliveryAssignmentRequest request) {
        return orderService.assignDeliveryPerson(principal.id(), orderId, request);
    }

    @PostMapping("/{orderId}/delivered")
    public OrderResponse markDelivered(@AuthenticationPrincipal UserPrincipal principal,
                                       @PathVariable @Positive Long orderId,
                                       @Valid @RequestBody(required = false) OrderStatusNoteRequest request) {
        return orderService.markDelivered(principal.id(), orderId, request == null ? null : request.note());
    }

    @PostMapping("/{orderId}/cod-payment/collected")
    public com.apnidukan.apnidukan.dto.response.PaymentResponse markCodCollected(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long orderId) {
        return paymentService.markCashOnDeliveryCollected(principal.id(), orderId);
    }

    @GetMapping("/{orderId}/status-history")
    public List<OrderStatusHistoryResponse> statusHistory(@AuthenticationPrincipal UserPrincipal principal,
                                                          @PathVariable @Positive Long orderId) {
        return orderService.shopkeeperHistory(principal.id(), orderId);
    }

    @GetMapping("/{orderId}/delivery-history")
    public List<OrderDeliveryHistoryResponse> deliveryHistory(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long orderId) {
        return orderService.shopkeeperDeliveryHistory(principal.id(), orderId);
    }
}
