package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.dto.request.PlaceOrderRequest;
import com.apnidukan.apnidukan.dto.request.DeliveryAssignmentRequest;
import com.apnidukan.apnidukan.entity.Cart;
import com.apnidukan.apnidukan.entity.CartItem;
import com.apnidukan.apnidukan.entity.CustomerAddress;
import com.apnidukan.apnidukan.entity.CustomerProfile;
import com.apnidukan.apnidukan.entity.EmailNotificationLog;
import com.apnidukan.apnidukan.entity.Order;
import com.apnidukan.apnidukan.entity.OrderItem;
import com.apnidukan.apnidukan.entity.OrderDeliveryHistory;
import com.apnidukan.apnidukan.entity.Product;
import com.apnidukan.apnidukan.entity.ProductCategory;
import com.apnidukan.apnidukan.entity.Shop;
import com.apnidukan.apnidukan.entity.ShopCategory;
import com.apnidukan.apnidukan.entity.Shopkeeper;
import com.apnidukan.apnidukan.entity.User;
import com.apnidukan.apnidukan.exception.ApiException;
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
import com.apnidukan.apnidukan.service.InventoryService;
import com.apnidukan.apnidukan.service.PaymentService;
import com.apnidukan.apnidukan.service.OrderService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTests {
    @Mock private CustomerProfileRepository customerRepository;
    @Mock private CustomerAddressRepository addressRepository;
    @Mock private CartRepository cartRepository;
    @Mock private CartItemRepository cartItemRepository;
    @Mock private OrderRepository orderRepository;
    @Mock private OrderItemRepository orderItemRepository;
    @Mock private OrderStatusHistoryRepository historyRepository;
    @Mock private OrderDeliveryHistoryRepository deliveryHistoryRepository;
    @Mock private ProductRepository productRepository;
    @Mock private EmailNotificationLogRepository emailLogRepository;
    @Mock private InventoryService inventoryService;
    @Mock private PaymentService paymentService;
    @Mock private EntityManager entityManager;
    @Mock private ApplicationEventPublisher eventPublisher;

    private OrderService service;

    @BeforeEach
    void setUp() {
        service = new OrderService(customerRepository, addressRepository, cartRepository, cartItemRepository,
                orderRepository, orderItemRepository, historyRepository, deliveryHistoryRepository,
                productRepository, emailLogRepository,
                inventoryService, paymentService, new ObjectMapper(), entityManager, eventPublisher);
    }

    @Test
    void createsCodOrderUsingDatabasePriceAndReservesStock() {
        CustomerProfile customer = customer(10L, user(7L, "customer@example.test"));
        Shop shop = shop(20L);
        Product product = product(30L, shop);
        Cart cart = new Cart();
        cart.setId(40L);
        cart.setCustomer(customer);
        cart.setShop(shop);
        CartItem cartItem = new CartItem();
        cartItem.setId(50L);
        cartItem.setCart(cart);
        cartItem.setProduct(product);
        cartItem.setQuantity(2);
        CustomerAddress address = address(customer);
        OrderItem orderItem = new OrderItem();
        List<OrderItem> savedItems = new java.util.ArrayList<>();

        when(customerRepository.findLockedByUserId(7L)).thenReturn(Optional.of(customer));
        when(cartRepository.findLockedByCustomerId(10L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findAllByCart_IdOrderByIdAsc(40L)).thenReturn(List.of(cartItem));
        when(addressRepository.findByIdAndCustomer_Id(60L, 10L)).thenReturn(Optional.of(address));
        when(productRepository.findLockedByIdsOrderById(List.of(30L))).thenReturn(List.of(product));
        doNothing().when(entityManager).refresh(product, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        when(orderRepository.saveAndFlush(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(70L);
            return order;
        });
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(invocation -> {
            OrderItem saved = invocation.getArgument(0);
            saved.setId(80L);
            savedItems.add(saved);
            return saved;
        });
        when(orderItemRepository.findAllByOrder_IdOrderByIdAsc(70L)).thenAnswer(invocation -> savedItems);
        when(historyRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(emailLogRepository.existsByIdempotencyKey(any())).thenReturn(false);
        AtomicLong logId = new AtomicLong(100L);
        when(emailLogRepository.saveAndFlush(any(EmailNotificationLog.class))).thenAnswer(invocation -> {
            EmailNotificationLog log = invocation.getArgument(0);
            log.setId(logId.getAndIncrement());
            return log;
        });

        var response = service.placeOrder(7L, new PlaceOrderRequest(60L, "Leave at the door", null));

        assertEquals("PENDING", response.orderStatus());
        assertEquals("CASH_ON_DELIVERY", response.paymentMethod());
        assertEquals(new BigDecimal("25.00"), response.subtotal());
        assertEquals(new BigDecimal("25.00"), response.totalAmount());
        assertEquals(new BigDecimal("12.50"), response.items().getFirst().unitPrice());
        verify(inventoryService).reserveForOrder(java.util.Map.of(30L, 2), 70L);
        verify(paymentService).initializeForOrder(any(Order.class),
                org.mockito.ArgumentMatchers.eq(
                        com.apnidukan.apnidukan.enums.PaymentMethod.CASH_ON_DELIVERY));
        verify(cartItemRepository).deleteAllByCart_Id(40L);
        assertEquals(null, cart.getShop());
        verify(eventPublisher, org.mockito.Mockito.times(2))
                .publishEvent(org.mockito.ArgumentMatchers.<Object>any());
    }

    @Test
    void rejectsOrderWhenAddressIsOutsideShopDeliveryRadius() {
        CustomerProfile customer = customer(10L, user(7L, "customer@example.test"));
        Shop shop = shop(20L);
        Cart cart = new Cart();
        cart.setId(40L);
        cart.setCustomer(customer);
        cart.setShop(shop);
        when(customerRepository.findLockedByUserId(7L)).thenReturn(Optional.of(customer));
        when(cartRepository.findLockedByCustomerId(10L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findAllByCart_IdOrderByIdAsc(40L)).thenReturn(List.of(new CartItem()));
        CustomerAddress address = address(customer);
        address.setLatitude(new BigDecimal("34.0000000"));
        address.setLongitude(new BigDecimal("34.0000000"));
        when(addressRepository.findByIdAndCustomer_Id(60L, 10L)).thenReturn(Optional.of(address));

        ApiException error = assertThrows(ApiException.class,
                () -> service.placeOrder(7L, new PlaceOrderRequest(60L, null, null)));

        assertEquals("OUTSIDE_DELIVERY_RADIUS", error.getCode());
        verify(productRepository, never()).findLockedByIdsOrderById(any());
        verify(inventoryService, never()).reserveForOrder(any(), anyLong());
    }

    @Test
    void preventsAnotherShopkeeperFromReadingAnOrder() {
        Order order = new Order();
        order.setShop(shop(20L));
        order.getShop().getShopkeeper().getUser().setId(99L);
        when(orderRepository.findLockedById(70L)).thenReturn(Optional.of(order));

        ApiException error = assertThrows(ApiException.class, () -> service.accept(7L, 70L, null));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verify(orderRepository, never()).save(any());
        verify(inventoryService, never()).restoreOrderStock(any(), anyLong(), any());
    }

    @Test
    void preventsAnotherShopkeeperFromAssigningDeliveryContact() {
        Order order = new Order();
        order.setId(70L);
        order.setShop(shop(20L));
        order.getShop().getShopkeeper().getUser().setId(99L);
        when(orderRepository.findLockedById(70L)).thenReturn(Optional.of(order));

        ApiException error = assertThrows(ApiException.class, () -> service.assignDeliveryPerson(7L, 70L,
                new DeliveryAssignmentRequest("Ravi", "+919876543210", null)));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verify(deliveryHistoryRepository, never()).save(any());
    }

    @Test
    void assignsInternalDeliveryContactAndAuditsTheAssignment() {
        Order order = new Order();
        order.setId(70L);
        order.setShop(shop(20L));
        order.setOrderStatus("ACCEPTED");
        when(orderRepository.findLockedById(70L)).thenReturn(Optional.of(order));
        when(orderItemRepository.findAllByOrder_IdOrderByIdAsc(70L)).thenReturn(List.of());
        when(deliveryHistoryRepository.save(any(OrderDeliveryHistory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.assignDeliveryPerson(90L, 70L,
                new DeliveryAssignmentRequest("Ravi", "+919876543210", "Take the side entrance"));

        assertEquals("Ravi", response.deliveryPersonName());
        assertEquals("+919876543210", response.deliveryContactPhone());
        org.junit.jupiter.api.Assertions.assertNotNull(response.deliveryAssignedAt());
        org.mockito.ArgumentCaptor<OrderDeliveryHistory> audit =
                org.mockito.ArgumentCaptor.forClass(OrderDeliveryHistory.class);
        verify(deliveryHistoryRepository).save(audit.capture());
        assertEquals("ASSIGNED", audit.getValue().getEventType());
        assertEquals("Take the side entrance", audit.getValue().getNotes());
    }

    @Test
    void movesReadyOrderOutForDeliveryWithTimestampHistoryAndCustomerEmail() {
        Order order = new Order();
        order.setId(70L);
        order.setOrderNumber("AD-70");
        order.setShop(shop(20L));
        order.setCustomer(customer(10L, user(7L, "customer@example.test")));
        order.setOrderStatus("READY");
        order.setDeliveryPersonName("Ravi");
        order.setDeliveryContactPhone("+919876543210");
        when(orderRepository.findLockedById(70L)).thenReturn(Optional.of(order));
        when(orderItemRepository.findAllByOrder_IdOrderByIdAsc(70L)).thenReturn(List.of());
        when(historyRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(deliveryHistoryRepository.save(any(OrderDeliveryHistory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(emailLogRepository.existsByIdempotencyKey(any())).thenReturn(false);
        when(emailLogRepository.saveAndFlush(any(EmailNotificationLog.class))).thenAnswer(invocation -> {
            EmailNotificationLog log = invocation.getArgument(0);
            log.setId(101L);
            return log;
        });

        var response = service.markOutForDelivery(90L, 70L, "Leaving the shop now");

        assertEquals("OUT_FOR_DELIVERY", response.orderStatus());
        org.junit.jupiter.api.Assertions.assertNotNull(response.outForDeliveryAt());
        assertEquals("Leaving the shop now", response.deliveryNotes());
        verify(deliveryHistoryRepository).save(org.mockito.ArgumentMatchers.argThat(
                history -> "OUT_FOR_DELIVERY".equals(history.getEventType())));
        verify(eventPublisher).publishEvent(org.mockito.ArgumentMatchers.argThat((Object event) ->
                event instanceof com.apnidukan.apnidukan.notification.OrderEmailEvent email
                        && "ORDER_OUT_FOR_DELIVERY".equals(email.notificationType())
                        && email.messageValue().contains("Ravi")));
    }

    @Test
    void onlyAllowsDeliveryCompletionFromOutForDelivery() {
        Order order = new Order();
        order.setId(70L);
        order.setShop(shop(20L));
        order.setOrderStatus("READY");
        when(orderRepository.findLockedById(70L)).thenReturn(Optional.of(order));

        ApiException error = assertThrows(ApiException.class, () -> service.markDelivered(90L, 70L, null));

        assertEquals("INVALID_ORDER_STATUS_TRANSITION", error.getCode());
        verify(deliveryHistoryRepository, never()).save(any());
    }

    @Test
    void marksOrderDeliveredAndSendsCustomerNotification() {
        Order order = new Order();
        order.setId(70L);
        order.setOrderNumber("AD-70");
        order.setShop(shop(20L));
        order.setCustomer(customer(10L, user(7L, "customer@example.test")));
        order.setOrderStatus("OUT_FOR_DELIVERY");
        when(orderRepository.findLockedById(70L)).thenReturn(Optional.of(order));
        when(orderItemRepository.findAllByOrder_IdOrderByIdAsc(70L)).thenReturn(List.of());
        when(historyRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(deliveryHistoryRepository.save(any(OrderDeliveryHistory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(emailLogRepository.existsByIdempotencyKey(any())).thenReturn(false);
        when(emailLogRepository.saveAndFlush(any(EmailNotificationLog.class))).thenAnswer(invocation -> {
            EmailNotificationLog log = invocation.getArgument(0);
            log.setId(102L);
            return log;
        });

        var response = service.markDelivered(90L, 70L, "Handed to customer");

        assertEquals("DELIVERED", response.orderStatus());
        org.junit.jupiter.api.Assertions.assertNotNull(response.deliveredAt());
        assertEquals("Handed to customer", response.deliveryNotes());
        verify(deliveryHistoryRepository).save(org.mockito.ArgumentMatchers.argThat(
                history -> "DELIVERED".equals(history.getEventType())));
        verify(eventPublisher).publishEvent(org.mockito.ArgumentMatchers.argThat((Object event) ->
                event instanceof com.apnidukan.apnidukan.notification.OrderEmailEvent email
                        && "ORDER_DELIVERED".equals(email.notificationType())));
    }

    @Test
    void trackingIsLimitedToTheOrderCustomer() {
        CustomerProfile customer = customer(10L, user(7L, "customer@example.test"));
        when(customerRepository.findByUser_Id(7L)).thenReturn(Optional.of(customer));
        when(orderRepository.findByIdAndCustomer_Id(70L, 10L)).thenReturn(Optional.empty());

        ApiException error = assertThrows(ApiException.class, () -> service.customerTracking(7L, 70L));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verify(deliveryHistoryRepository, never()).findAllByOrder_IdOrderByCreatedAtAscIdAsc(70L);
    }

    @Test
    void rejectingPendingOrderRestoresReservedStockAndRecordsRejection() {
        CustomerProfile customer = customer(10L, user(7L, "customer@example.test"));
        Order order = new Order();
        order.setId(70L);
        order.setCustomer(customer);
        order.setShop(shop(20L));
        order.setOrderStatus("PENDING");
        Product product = product(30L, order.getShop());
        OrderItem orderItem = new OrderItem();
        orderItem.setProduct(product);
        orderItem.setQuantity(2);
        when(orderRepository.findLockedById(70L)).thenReturn(Optional.of(order));
        when(orderItemRepository.findAllByOrder_IdOrderByIdAsc(70L)).thenReturn(List.of(orderItem));
        when(historyRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(emailLogRepository.existsByIdempotencyKey(any())).thenReturn(false);
        when(emailLogRepository.saveAndFlush(any(EmailNotificationLog.class))).thenAnswer(invocation -> {
            EmailNotificationLog log = invocation.getArgument(0);
            log.setId(101L);
            return log;
        });

        var response = service.reject(90L, 70L, "Unable to fulfill this order");

        assertEquals("REJECTED", response.orderStatus());
        verify(inventoryService).restoreOrderStock(
                org.mockito.ArgumentMatchers.eq(java.util.Map.of(30L, 2)),
                org.mockito.ArgumentMatchers.eq(70L),
                org.mockito.ArgumentMatchers.contains("Unable to fulfill"));
    }

    @Test
    void doesNotAllowSkippingOrderPreparationState() {
        Order order = new Order();
        order.setId(70L);
        order.setShop(shop(20L));
        order.setOrderStatus("ACCEPTED");
        when(orderRepository.findLockedById(70L)).thenReturn(Optional.of(order));

        ApiException error = assertThrows(ApiException.class, () -> service.markReady(90L, 70L, null));

        assertEquals("INVALID_ORDER_STATUS_TRANSITION", error.getCode());
        verify(historyRepository, never()).save(any());
    }

    private CustomerProfile customer(Long id, User user) {
        CustomerProfile customer = new CustomerProfile();
        customer.setId(id);
        customer.setUser(user);
        return customer;
    }

    private User user(Long id, String email) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setFullName("Test User");
        return user;
    }

    private Shop shop(Long id) {
        ShopCategory category = new ShopCategory();
        category.setActive(true);
        User ownerUser = user(90L, "shop@example.test");
        Shopkeeper owner = new Shopkeeper();
        owner.setUser(ownerUser);
        Shop shop = new Shop();
        shop.setId(id);
        shop.setCategory(category);
        shop.setShopkeeper(owner);
        shop.setApprovalStatus("APPROVED");
        shop.setShopStatus("OPEN");
        shop.setLatitude(new BigDecimal("28.0000000"));
        shop.setLongitude(new BigDecimal("77.0000000"));
        shop.setDeliveryRadiusKm(new BigDecimal("5.00"));
        shop.setMinimumOrderAmount(new BigDecimal("1.00"));
        shop.setShopName("Local Shop");
        return shop;
    }

    private Product product(Long id, Shop shop) {
        ProductCategory category = new ProductCategory();
        category.setActive(true);
        Product product = new Product();
        product.setId(id);
        product.setShop(shop);
        product.setCategory(category);
        product.setProductName("Milk");
        product.setSku("MILK-1");
        product.setSellingPrice(new BigDecimal("12.50"));
        product.setStockQuantity(10);
        product.setProductStatus("ACTIVE");
        return product;
    }

    private CustomerAddress address(CustomerProfile customer) {
        CustomerAddress address = new CustomerAddress();
        address.setId(60L);
        address.setCustomer(customer);
        address.setAddressType("HOME");
        address.setArea("Central");
        address.setCity("Delhi");
        address.setState("Delhi");
        address.setPincode("110001");
        address.setLatitude(new BigDecimal("28.0000000"));
        address.setLongitude(new BigDecimal("77.0000000"));
        return address;
    }
}
