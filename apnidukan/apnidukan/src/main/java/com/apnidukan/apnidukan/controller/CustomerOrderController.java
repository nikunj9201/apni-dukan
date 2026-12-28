package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.request.OrderStatusNoteRequest;
import com.apnidukan.apnidukan.dto.request.PlaceOrderRequest;
import com.apnidukan.apnidukan.dto.response.OrderResponse;
import com.apnidukan.apnidukan.dto.response.OrderStatusHistoryResponse;
import com.apnidukan.apnidukan.dto.response.OrderTrackingResponse;
import com.apnidukan.apnidukan.security.UserPrincipal;
import com.apnidukan.apnidukan.service.OrderService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Validated
@PreAuthorize("hasRole('CUSTOMER')")
@RequestMapping("/api/v1/customer/me/orders")
public class CustomerOrderController {
    private final OrderService orderService;

    public CustomerOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public OrderResponse placeOrder(@AuthenticationPrincipal UserPrincipal principal,
                                    @Valid @RequestBody PlaceOrderRequest request) {
        return orderService.placeOrder(principal.id(), request);
    }

    @GetMapping
    public Page<OrderResponse> listOrders(@AuthenticationPrincipal UserPrincipal principal,
                                          @RequestParam(defaultValue = "0") @PositiveOrZero int page,
                                          @RequestParam(defaultValue = "20") @Positive int size) {
        return orderService.customerOrders(principal.id(), page, size);
    }

    @GetMapping("/{orderId}")
    public OrderResponse getOrder(@AuthenticationPrincipal UserPrincipal principal,
                                  @PathVariable @Positive Long orderId) {
        return orderService.customerOrder(principal.id(), orderId);
    }

    @GetMapping("/{orderId}/tracking")
    public OrderTrackingResponse tracking(@AuthenticationPrincipal UserPrincipal principal,
                                          @PathVariable @Positive Long orderId) {
        return orderService.customerTracking(principal.id(), orderId);
    }

    @PostMapping("/{orderId}/cancel")
    public OrderResponse cancel(@AuthenticationPrincipal UserPrincipal principal,
                                @PathVariable @Positive Long orderId,
                                @Valid @RequestBody(required = false) OrderStatusNoteRequest request) {
        return orderService.cancelCustomerOrder(principal.id(), orderId,
                request == null ? null : request.note());
    }

    @GetMapping("/{orderId}/status-history")
    public List<OrderStatusHistoryResponse> statusHistory(@AuthenticationPrincipal UserPrincipal principal,
                                                          @PathVariable @Positive Long orderId) {
        return orderService.customerHistory(principal.id(), orderId);
    }
}
