package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.dto.request.PlaceOrderRequest;
import com.apnidukan.apnidukan.dto.request.DeliveryAssignmentRequest;
import com.apnidukan.apnidukan.dto.response.OrderDeliveryHistoryResponse;
import com.apnidukan.apnidukan.dto.response.OrderItemResponse;
import com.apnidukan.apnidukan.dto.response.OrderResponse;
import com.apnidukan.apnidukan.dto.response.OrderStatusHistoryResponse;
import com.apnidukan.apnidukan.dto.response.OrderTrackingResponse;
import com.apnidukan.apnidukan.entity.Cart;
import com.apnidukan.apnidukan.entity.CartItem;
import com.apnidukan.apnidukan.entity.CustomerAddress;
import com.apnidukan.apnidukan.entity.CustomerProfile;
import com.apnidukan.apnidukan.entity.EmailNotificationLog;
import com.apnidukan.apnidukan.entity.Order;
import com.apnidukan.apnidukan.entity.OrderItem;
import com.apnidukan.apnidukan.entity.OrderDeliveryHistory;
import com.apnidukan.apnidukan.entity.OrderStatusHistory;
import com.apnidukan.apnidukan.entity.Product;
import com.apnidukan.apnidukan.entity.Shop;
import com.apnidukan.apnidukan.entity.User;
import com.apnidukan.apnidukan.enums.OrderStatus;
import com.apnidukan.apnidukan.enums.PaymentMethod;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.notification.OrderEmailEvent;
import com.apnidukan.apnidukan.repository.CartItemRepository;
import com.apnidukan.apnidukan.repository.CartRepository;
import com.apnidukan.apnidukan.repository.CustomerAddressRepository;
import com.apnidukan.apnidukan.repository.CustomerProfileRepository;
import com.apnidukan.apnidukan.repository.EmailNotificationLogRepository;
import com.apnidukan.apnidukan.repository.OrderItemRepository;
import com.apnidukan.apnidukan.repository.OrderDeliveryHistoryRepository;
import com.apnidukan.apnidukan.repository.OrderRepository;
import com.apnidukan.apnidukan.repository.OrderStatusHistoryRepository;
import com.apnidukan.apnidukan.repository.ProductRepository;
import com.apnidukan.apnidukan.repository.ShopRepository;
import com.apnidukan.apnidukan.util.GeoDistance;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.time.LocalDateTime;

@Service
public class OrderService {
    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final CustomerProfileRepository customerRepository;
    private final CustomerAddressRepository addressRepository;
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final OrderDeliveryHistoryRepository deliveryHistoryRepository;
    private final ProductRepository productRepository;
    private final EmailNotificationLogRepository emailLogRepository;
    private final InventoryService inventoryService;
    private final PaymentService paymentService;
    private final ObjectMapper objectMapper;
    private final EntityManager entityManager;
    private final ApplicationEventPublisher eventPublisher;

    public OrderService(CustomerProfileRepository customerRepository,
                        CustomerAddressRepository addressRepository,
                        CartRepository cartRepository, CartItemRepository cartItemRepository,
                        OrderRepository orderRepository, OrderItemRepository orderItemRepository,
                        OrderStatusHistoryRepository historyRepository,
                        OrderDeliveryHistoryRepository deliveryHistoryRepository,
                        ProductRepository productRepository,
                        EmailNotificationLogRepository emailLogRepository, InventoryService inventoryService,
                        PaymentService paymentService,
                        ObjectMapper objectMapper, EntityManager entityManager,
                        ApplicationEventPublisher eventPublisher) {
        this.customerRepository = customerRepository;
        this.addressRepository = addressRepository;
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.historyRepository = historyRepository;
        this.deliveryHistoryRepository = deliveryHistoryRepository;
        this.productRepository = productRepository;
        this.emailLogRepository = emailLogRepository;
        this.inventoryService = inventoryService;
        this.paymentService = paymentService;
        this.objectMapper = objectMapper;
        this.entityManager = entityManager;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public OrderResponse placeOrder(Long userId, PlaceOrderRequest request) {
        CustomerProfile customer = customerRepository.findLockedByUserId(userId)
                .orElseThrow(this::customerNotFound);
        Cart cart = cartRepository.findLockedByCustomerId(customer.getId())
                .orElseThrow(this::emptyCart);
        List<CartItem> cartItems = cartItemRepository.findAllByCart_IdOrderByIdAsc(cart.getId());
        if (cartItems.isEmpty() || cart.getShop() == null) {
            throw emptyCart();
        }

        CustomerAddress address = addressRepository.findByIdAndCustomer_Id(request.addressId(), customer.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ADDRESS_NOT_FOUND",
                        "Delivery address not found"));
        Shop shop = cart.getShop();
        validateOrderableShop(shop);
        validateDeliveryAddress(address, shop);

        List<Long> productIds = cartItems.stream().map(item -> item.getProduct().getId()).sorted().toList();
        List<Product> lockedProducts = productRepository.findLockedByIdsOrderById(productIds);
        if (lockedProducts.size() != productIds.size()) {
            throw productUnavailable();
        }
        lockedProducts.forEach(product -> entityManager.refresh(product, LockModeType.PESSIMISTIC_WRITE));

        BigDecimal subtotal = ZERO;
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (CartItem cartItem : cartItems) {
            Product product = cartItem.getProduct();
            validateOrderableProduct(product, shop, cartItem.getQuantity());
            subtotal = subtotal.add(product.getSellingPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity())));
            quantities.put(product.getId(), cartItem.getQuantity());
        }
        if (subtotal.compareTo(shop.getMinimumOrderAmount()) < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MINIMUM_ORDER_NOT_MET",
                    "Order subtotal is below the shop's minimum order amount");
        }
        PaymentMethod paymentMethod;
        try {
            paymentMethod = request.paymentMethod() == null
                    ? PaymentMethod.CASH_ON_DELIVERY : PaymentMethod.valueOf(request.paymentMethod());
        } catch (IllegalArgumentException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PAYMENT_METHOD",
                    "Payment method must be ONLINE or CASH_ON_DELIVERY");
        }

        Order order = new Order();
        order.setCustomer(customer);
        order.setShop(shop);
        order.setOrderNumber("AD-" + UUID.randomUUID().toString().replace("-", ""));
        order.setSubtotal(subtotal);
        order.setDeliveryCharge(ZERO);
        order.setDiscountAmount(ZERO);
        order.setPlatformCommission(ZERO);
        order.setTotalAmount(subtotal);
        order.setPaymentMethod(paymentMethod.name());
        order.setPaymentStatus("PENDING");
        order.setOrderStatus(paymentMethod == PaymentMethod.ONLINE
                ? OrderStatus.PENDING_PAYMENT.name() : OrderStatus.PENDING.name());
        order.setDeliveryAddressSnapshot(snapshotAddress(address));
        if (shop.getEstimatedDeliveryMinutes() > 0) {
            order.setEstimatedDeliveryAt(LocalDateTime.now().plusMinutes(shop.getEstimatedDeliveryMinutes()));
        }
        order.setCustomerNotes(request.customerNotes() == null ? null : request.customerNotes().trim());
        order = orderRepository.saveAndFlush(order);
        paymentService.initializeForOrder(order, paymentMethod);

        for (CartItem cartItem : cartItems) {
            Product product = cartItem.getProduct();
            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setProduct(product);
            orderItem.setProductName(product.getProductName());
            orderItem.setProductSku(product.getSku());
            orderItem.setQuantity(cartItem.getQuantity());
            orderItem.setUnitPrice(product.getSellingPrice());
            orderItem.setTotalPrice(product.getSellingPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity())));
            orderItemRepository.save(orderItem);
        }
        inventoryService.reserveForOrder(quantities, order.getId());
        saveHistory(order, null, paymentMethod == PaymentMethod.ONLINE
                ? OrderStatus.PENDING_PAYMENT : OrderStatus.PENDING, customer.getUser(), "Order placed");
        cartItemRepository.deleteAllByCart_Id(cart.getId());
        cart.setShop(null);
        notifyOrder(order, "ORDER_PLACED");
        entityManager.flush();
        entityManager.refresh(order);
        return toResponse(order, orderItemRepository.findAllByOrder_IdOrderByIdAsc(order.getId()));
    }

    @Transactional(readOnly = true)
    public Page<OrderResponse> customerOrders(Long userId, int page, int size) {
        validatePage(page, size);
        CustomerProfile customer = customerRepository.findByUser_Id(userId).orElseThrow(this::customerNotFound);
        Page<Order> orders = orderRepository.findAllByCustomer_IdOrderByCreatedAtDesc(customer.getId(),
                PageRequest.of(page, size));
        return mapPage(orders);
    }

    @Transactional(readOnly = true)
    public OrderResponse customerOrder(Long userId, Long orderId) {
        CustomerProfile customer = customerRepository.findByUser_Id(userId).orElseThrow(this::customerNotFound);
        Order order = orderRepository.findByIdAndCustomer_Id(orderId, customer.getId())
                .orElseThrow(this::orderNotFound);
        return toResponse(order, orderItemRepository.findAllByOrder_IdOrderByIdAsc(orderId));
    }

    @Transactional
    public OrderResponse cancelCustomerOrder(Long userId, Long orderId, String note) {
        CustomerProfile customer = customerRepository.findByUser_Id(userId).orElseThrow(this::customerNotFound);
        Order order = orderRepository.findLockedById(orderId).orElseThrow(this::orderNotFound);
        if (!order.getCustomer().getId().equals(customer.getId())) {
            throw orderNotFound();
        }
        if (!OrderStatus.PENDING.name().equals(order.getOrderStatus())) {
            throw invalidTransition("Customers may cancel only pending orders");
        }
        inventoryService.restoreOrderStock(orderQuantities(orderId), orderId, "Customer cancelled order");
        paymentService.cancelUncapturedPayment(orderId, "Customer cancelled order");
        changeStatus(order, OrderStatus.CANCELLED, customer.getUser(), note);
        notifyOrder(order, "ORDER_CANCELLED");
        return toResponse(order, orderItemRepository.findAllByOrder_IdOrderByIdAsc(orderId));
    }

    @Transactional(readOnly = true)
    public Page<OrderResponse> shopkeeperOrders(Long userId, int page, int size) {
        validatePage(page, size);
        Page<Order> orders = orderRepository.findAllByShop_Shopkeeper_User_IdOrderByCreatedAtDesc(userId,
                PageRequest.of(page, size));
        return mapPage(orders);
    }

    @Transactional(readOnly = true)
    public Page<OrderResponse> acceptedShopkeeperOrders(Long userId, int page, int size) {
        validatePage(page, size);
        Page<Order> orders = orderRepository.findAllByShop_Shopkeeper_User_IdAndOrderStatusInOrderByCreatedAtDesc(
                userId, List.of(OrderStatus.ACCEPTED.name(), OrderStatus.PREPARING.name(),
                        OrderStatus.READY.name(), OrderStatus.OUT_FOR_DELIVERY.name()),
                PageRequest.of(page, size));
        return mapPage(orders);
    }

    @Transactional(readOnly = true)
    public OrderResponse shopkeeperOrder(Long userId, Long orderId) {
        Order order = orderRepository.findByIdAndShop_Shopkeeper_User_Id(orderId, userId)
                .orElseThrow(this::orderNotFound);
        return toResponse(order, orderItemRepository.findAllByOrder_IdOrderByIdAsc(orderId));
    }

    @Transactional
    public OrderResponse accept(Long userId, Long orderId, String note) {
        return changeShopkeeperStatus(userId, orderId, OrderStatus.ACCEPTED, note);
    }

    @Transactional
    public OrderResponse reject(Long userId, Long orderId, String reason) {
        Order order = lockOwnedShopkeeperOrder(userId, orderId);
        requireStatus(order, OrderStatus.PENDING);
        inventoryService.restoreOrderStock(orderQuantities(orderId), orderId, "Shopkeeper rejected order: " + reason);
        paymentService.cancelUncapturedPayment(orderId, "Shopkeeper rejected order: " + reason);
        changeStatus(order, OrderStatus.REJECTED, order.getShop().getShopkeeper().getUser(), reason);
        notifyOrder(order, "ORDER_REJECTED");
        return toResponse(order, orderItemRepository.findAllByOrder_IdOrderByIdAsc(orderId));
    }

    @Transactional
    public OrderResponse markPreparing(Long userId, Long orderId, String note) {
        return changeShopkeeperStatus(userId, orderId, OrderStatus.PREPARING, note);
    }

    @Transactional
    public OrderResponse markReady(Long userId, Long orderId, String note) {
        return changeShopkeeperStatus(userId, orderId, OrderStatus.READY, note);
    }

    @Transactional
    public OrderResponse markOutForDelivery(Long userId, Long orderId, String note) {
        return changeShopkeeperStatus(userId, orderId, OrderStatus.OUT_FOR_DELIVERY, note);
    }

    @Transactional
    public OrderResponse markDelivered(Long userId, Long orderId, String note) {
        return changeShopkeeperStatus(userId, orderId, OrderStatus.DELIVERED, note);
    }

    @Transactional
    public OrderResponse assignDeliveryPerson(Long userId, Long orderId, DeliveryAssignmentRequest request) {
        Order order = lockOwnedShopkeeperOrder(userId, orderId);
        OrderStatus status = OrderStatus.valueOf(order.getOrderStatus());
        if (status != OrderStatus.ACCEPTED && status != OrderStatus.PREPARING
                && status != OrderStatus.READY && status != OrderStatus.OUT_FOR_DELIVERY) {
            throw invalidTransition("Delivery details can only be assigned to an accepted, undelivered order");
        }
        order.setDeliveryPersonName(request.deliveryPersonName().trim());
        order.setDeliveryContactPhone(request.deliveryContactPhone().trim());
        order.setDeliveryAssignedAt(LocalDateTime.now());
        recordDeliveryHistory(order, order.getShop().getShopkeeper().getUser(),
                "ASSIGNED", request.note());
        return toResponse(order, orderItemRepository.findAllByOrder_IdOrderByIdAsc(orderId));
    }

    @Transactional(readOnly = true)
    public OrderTrackingResponse customerTracking(Long userId, Long orderId) {
        CustomerProfile customer = customerRepository.findByUser_Id(userId).orElseThrow(this::customerNotFound);
        Order order = orderRepository.findByIdAndCustomer_Id(orderId, customer.getId())
                .orElseThrow(this::orderNotFound);
        List<OrderStatusHistoryResponse> statusHistory =
                historyRepository.findAllByOrder_IdOrderByCreatedAtAscIdAsc(orderId).stream()
                        .map(this::historyResponse).toList();
        List<OrderDeliveryHistoryResponse> deliveryHistory =
                deliveryHistoryRepository.findAllByOrder_IdOrderByCreatedAtAscIdAsc(orderId).stream()
                        .map(this::deliveryHistoryResponse).toList();
        return new OrderTrackingResponse(order.getId(), order.getOrderNumber(), order.getShop().getShopName(),
                order.getOrderStatus(), order.getEstimatedDeliveryAt(), order.getOutForDeliveryAt(),
                order.getDeliveredAt(), order.getDeliveryPersonName(), order.getDeliveryContactPhone(),
                order.getDeliveryNotes(), statusHistory, deliveryHistory);
    }

    @Transactional(readOnly = true)
    public List<OrderDeliveryHistoryResponse> shopkeeperDeliveryHistory(Long userId, Long orderId) {
        orderRepository.findByIdAndShop_Shopkeeper_User_Id(orderId, userId).orElseThrow(this::orderNotFound);
        return deliveryHistoryRepository.findAllByOrder_IdOrderByCreatedAtAscIdAsc(orderId).stream()
                .map(this::deliveryHistoryResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderStatusHistoryResponse> customerHistory(Long userId, Long orderId) {
        CustomerProfile customer = customerRepository.findByUser_Id(userId).orElseThrow(this::customerNotFound);
        Order order = orderRepository.findByIdAndCustomer_Id(orderId, customer.getId())
                .orElseThrow(this::orderNotFound);
        return historyRepository.findAllByOrder_IdOrderByCreatedAtAscIdAsc(order.getId()).stream()
                .map(this::historyResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderStatusHistoryResponse> shopkeeperHistory(Long userId, Long orderId) {
        Order order = orderRepository.findByIdAndShop_Shopkeeper_User_Id(orderId, userId)
                .orElseThrow(this::orderNotFound);
        return historyRepository.findAllByOrder_IdOrderByCreatedAtAscIdAsc(order.getId()).stream()
                .map(this::historyResponse).toList();
    }

    private OrderResponse changeShopkeeperStatus(Long userId, Long orderId, OrderStatus next, String note) {
        Order order = lockOwnedShopkeeperOrder(userId, orderId);
        OrderStatus current = OrderStatus.valueOf(order.getOrderStatus());
        boolean allowed = switch (next) {
            case ACCEPTED -> current == OrderStatus.PENDING;
            case PREPARING -> current == OrderStatus.ACCEPTED;
            case READY -> current == OrderStatus.PREPARING;
            case OUT_FOR_DELIVERY -> current == OrderStatus.READY;
            case DELIVERED -> current == OrderStatus.OUT_FOR_DELIVERY;
            default -> false;
        };
        if (!allowed) {
            throw invalidTransition("Order cannot transition from " + current + " to " + next);
        }
        User actor = order.getShop().getShopkeeper().getUser();
        if (next == OrderStatus.OUT_FOR_DELIVERY) {
            order.setOutForDeliveryAt(LocalDateTime.now());
            if (note != null && !note.isBlank()) {
                order.setDeliveryNotes(note.trim());
            }
            recordDeliveryHistory(order, actor, "OUT_FOR_DELIVERY", note);
        } else if (next == OrderStatus.DELIVERED) {
            order.setDeliveredAt(LocalDateTime.now());
            if (note != null && !note.isBlank()) {
                order.setDeliveryNotes(note.trim());
            }
            recordDeliveryHistory(order, actor, "DELIVERED", note);
        }
        changeStatus(order, next, actor, note);
        notifyOrder(order, "ORDER_" + next.name());
        return toResponse(order, orderItemRepository.findAllByOrder_IdOrderByIdAsc(orderId));
    }

    private Order lockOwnedShopkeeperOrder(Long userId, Long orderId) {
        Order order = orderRepository.findLockedById(orderId).orElseThrow(this::orderNotFound);
        if (!order.getShop().getShopkeeper().getUser().getId().equals(userId)) {
            throw orderNotFound();
        }
        return order;
    }

    private void changeStatus(Order order, OrderStatus next, User actor, String note) {
        OrderStatus previous = OrderStatus.valueOf(order.getOrderStatus());
        order.setOrderStatus(next.name());
        saveHistory(order, previous, next, actor, note);
    }

    private void saveHistory(Order order, OrderStatus previous, OrderStatus next, User actor, String note) {
        OrderStatusHistory history = new OrderStatusHistory();
        history.setOrder(order);
        history.setPreviousStatus(previous == null ? null : previous.name());
        history.setNewStatus(next.name());
        history.setChangedBy(actor);
        history.setNotes(note == null || note.isBlank() ? null : note.trim());
        historyRepository.save(history);
    }

    private void recordDeliveryHistory(Order order, User actor, String eventType, String note) {
        OrderDeliveryHistory history = new OrderDeliveryHistory();
        history.setOrder(order);
        history.setChangedBy(actor);
        history.setEventType(eventType);
        history.setDeliveryPersonName(order.getDeliveryPersonName());
        history.setDeliveryContactPhone(order.getDeliveryContactPhone());
        history.setNotes(note == null || note.isBlank() ? null : note.trim());
        deliveryHistoryRepository.save(history);
    }

    private void notifyOrder(Order order, String type) {
        if ("ORDER_PLACED".equals(type)) {
            sendOrderEmail(order.getShop().getShopkeeper().getUser(), order, type,
                    "New order received", "A new order " + order.getOrderNumber() + " has been placed.");
            sendOrderEmail(order.getCustomer().getUser(), order, type,
                    "Order placed", "Your order " + order.getOrderNumber() + " was placed successfully.");
        } else {
            String message = switch (order.getOrderStatus()) {
                case "OUT_FOR_DELIVERY" -> "Your order " + order.getOrderNumber()
                        + " is out for delivery."
                        + (order.getDeliveryPersonName() == null ? ""
                        : " Delivery contact: " + order.getDeliveryPersonName() + " "
                        + order.getDeliveryContactPhone() + ".");
                case "DELIVERED" -> "Your order " + order.getOrderNumber() + " has been delivered.";
                default -> "Your order " + order.getOrderNumber() + " is now " + order.getOrderStatus() + ".";
            };
            sendOrderEmail(order.getCustomer().getUser(), order, type,
                    "Order " + order.getOrderStatus().toLowerCase().replace('_', ' '),
                    message);
        }
    }

    private void sendOrderEmail(User recipient, Order order, String type, String subject, String message) {
        if (recipient.getEmail() == null || recipient.getEmail().isBlank()) {
            return;
        }
        String key = "order-" + order.getId() + "-" + type + "-" + recipient.getId();
        if (emailLogRepository.existsByIdempotencyKey(key)) {
            return;
        }
        EmailNotificationLog log = new EmailNotificationLog();
        log.setRecipientEmail(recipient.getEmail());
        log.setNotificationType(type);
        log.setSubject(subject);
        log.setDeliveryStatus("PENDING");
        log.setReferenceType("ORDER");
        log.setReferenceId(order.getId());
        log.setIdempotencyKey(key);
        log = emailLogRepository.saveAndFlush(log);
        eventPublisher.publishEvent(new OrderEmailEvent(log.getId(), recipient.getEmail(), subject,
                recipient.getFullName(), message, type));
    }

    private Map<Long, Integer> orderQuantities(Long orderId) {
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (OrderItem item : orderItemRepository.findAllByOrder_IdOrderByIdAsc(orderId)) {
            if (item.getProduct() != null) {
                quantities.put(item.getProduct().getId(), item.getQuantity());
            }
        }
        return quantities;
    }

    private Page<OrderResponse> mapPage(Page<Order> orders) {
        if (orders.isEmpty()) {
            return orders.map(order -> toResponse(order, List.of()));
        }
        List<Long> orderIds = orders.getContent().stream().map(Order::getId).toList();
        Map<Long, List<OrderItem>> itemsByOrder = new LinkedHashMap<>();
        orderItemRepository.findAllByOrder_IdInOrderByOrder_IdAscIdAsc(orderIds).forEach(item ->
                itemsByOrder.computeIfAbsent(item.getOrder().getId(), ignored -> new ArrayList<>()).add(item));
        return orders.map(order -> toResponse(order, itemsByOrder.getOrDefault(order.getId(), List.of())));
    }

    private OrderResponse toResponse(Order order, List<OrderItem> items) {
        List<OrderItemResponse> itemResponses = items.stream().map(item -> new OrderItemResponse(
                item.getId(), item.getProduct() == null ? null : item.getProduct().getId(),
                item.getProductName(), item.getProductSku(), item.getQuantity(),
                item.getUnitPrice(), item.getTotalPrice())).toList();
        return new OrderResponse(order.getId(), order.getOrderNumber(), order.getShop().getId(),
                order.getShop().getShopName(), order.getOrderStatus(), order.getPaymentMethod(),
                order.getPaymentStatus(), order.getSubtotal(), order.getDiscountAmount(),
                order.getDeliveryCharge(), order.getTotalAmount(), order.getDeliveryAddressSnapshot(),
                order.getCustomerNotes(), itemResponses, order.getCreatedAt(), order.getDeliveryPersonName(),
                order.getDeliveryContactPhone(), order.getDeliveryAssignedAt(), order.getEstimatedDeliveryAt(),
                order.getOutForDeliveryAt(), order.getDeliveredAt(), order.getDeliveryNotes());
    }

    private OrderStatusHistoryResponse historyResponse(OrderStatusHistory history) {
        return new OrderStatusHistoryResponse(history.getId(), history.getPreviousStatus(),
                history.getNewStatus(), history.getNotes(), history.getCreatedAt());
    }

    private OrderDeliveryHistoryResponse deliveryHistoryResponse(OrderDeliveryHistory history) {
        return new OrderDeliveryHistoryResponse(history.getId(), history.getEventType(),
                history.getDeliveryPersonName(), history.getDeliveryContactPhone(),
                history.getNotes(), history.getCreatedAt());
    }

    private void validateOrderableShop(Shop shop) {
        if (!"APPROVED".equals(shop.getApprovalStatus()) || !shop.getCategory().isActive()
                || !"OPEN".equals(shop.getShopStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "SHOP_UNAVAILABLE",
                    "This shop is not currently accepting orders");
        }
    }

    private void validateDeliveryAddress(CustomerAddress address, Shop shop) {
        if (address.getLatitude() == null || address.getLongitude() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ADDRESS_LOCATION_REQUIRED",
                    "A delivery address with latitude and longitude is required to verify delivery coverage");
        }
        double distance = GeoDistance.haversineKm(address.getLatitude().doubleValue(),
                address.getLongitude().doubleValue(), shop.getLatitude().doubleValue(),
                shop.getLongitude().doubleValue());
        if (distance > shop.getDeliveryRadiusKm().doubleValue()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "OUTSIDE_DELIVERY_RADIUS",
                    "The delivery address is outside this shop's delivery radius");
        }
    }

    private void validateOrderableProduct(Product product, Shop shop, int quantity) {
        if (quantity <= 0 || !product.getShop().getId().equals(shop.getId())
                || !"ACTIVE".equals(product.getProductStatus()) || !product.getCategory().isActive()
                || product.getStockQuantity() < quantity) {
            throw productUnavailable();
        }
    }

    private String snapshotAddress(CustomerAddress address) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("addressType", address.getAddressType());
        values.put("houseNumber", address.getHouseNumber());
        values.put("street", address.getStreet());
        values.put("area", address.getArea());
        values.put("landmark", address.getLandmark());
        values.put("city", address.getCity());
        values.put("state", address.getState());
        values.put("pincode", address.getPincode());
        values.put("latitude", address.getLatitude());
        values.put("longitude", address.getLongitude());
        try {
            return objectMapper.writeValueAsString(values);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize the delivery address snapshot", exception);
        }
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PAGE",
                    "page must be non-negative and size must be between 1 and 100");
        }
    }

    private void requireStatus(Order order, OrderStatus status) {
        if (!status.name().equals(order.getOrderStatus())) {
            throw invalidTransition("Order cannot transition from " + order.getOrderStatus());
        }
    }

    private ApiException invalidTransition(String message) {
        return new ApiException(HttpStatus.CONFLICT, "INVALID_ORDER_STATUS_TRANSITION", message);
    }

    private ApiException customerNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "CUSTOMER_PROFILE_NOT_FOUND", "Customer profile not found");
    }

    private ApiException orderNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found");
    }

    private ApiException emptyCart() {
        return new ApiException(HttpStatus.BAD_REQUEST, "CART_EMPTY", "Add products to your cart before ordering");
    }

    private ApiException productUnavailable() {
        return new ApiException(HttpStatus.CONFLICT, "PRODUCT_UNAVAILABLE",
                "A product in your cart is unavailable or has insufficient stock");
    }
}
