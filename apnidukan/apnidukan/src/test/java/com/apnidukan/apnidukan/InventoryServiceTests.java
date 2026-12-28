package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.entity.EmailNotificationLog;
import com.apnidukan.apnidukan.entity.InventoryTransaction;
import com.apnidukan.apnidukan.entity.Product;
import com.apnidukan.apnidukan.entity.Shop;
import com.apnidukan.apnidukan.entity.Shopkeeper;
import com.apnidukan.apnidukan.entity.StockAlertLog;
import com.apnidukan.apnidukan.entity.User;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.notification.StockAlertEmailEvent;
import com.apnidukan.apnidukan.repository.EmailNotificationLogRepository;
import com.apnidukan.apnidukan.repository.InventoryTransactionRepository;
import com.apnidukan.apnidukan.repository.ProductRepository;
import com.apnidukan.apnidukan.repository.ShopRepository;
import com.apnidukan.apnidukan.repository.ShopkeeperRepository;
import com.apnidukan.apnidukan.repository.StockAlertLogRepository;
import com.apnidukan.apnidukan.service.InventoryService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTests {
    private static final long USER_ID = 44L;
    private static final long SHOP_ID = 27L;
    private static final long PRODUCT_ID = 6L;

    @Mock private ProductRepository productRepository;
    @Mock private ShopRepository shopRepository;
    @Mock private ShopkeeperRepository shopkeeperRepository;
    @Mock private InventoryTransactionRepository transactionRepository;
    @Mock private StockAlertLogRepository stockAlertRepository;
    @Mock private EmailNotificationLogRepository emailLogRepository;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private EntityManager entityManager;

    private InventoryService service;
    private Product product;
    private Shop shop;
    private Shopkeeper shopkeeper;

    @BeforeEach
    void setUp() {
        service = new InventoryService(productRepository, shopRepository, shopkeeperRepository,
                transactionRepository, stockAlertRepository, emailLogRepository, eventPublisher, entityManager);
        User user = new User();
        user.setId(USER_ID);
        user.setEmail("owner@example.com");
        user.setFullName("Shop Owner");
        shopkeeper = new Shopkeeper();
        shopkeeper.setId(3L);
        shopkeeper.setUser(user);
        shop = new Shop();
        shop.setId(SHOP_ID);
        shop.setShopName("Local Store");
        shop.setShopkeeper(shopkeeper);
        product = new Product();
        product.setId(PRODUCT_ID);
        product.setShop(shop);
        product.setProductName("Milk");
        product.setProductStatus("ACTIVE");
        product.setStockQuantity(10);
        product.setMinimumStockLevel(5);
        when(shopkeeperRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(shopkeeper));
        lenient().when(shopRepository.findByIdAndShopkeeper_Id(SHOP_ID, shopkeeper.getId()))
                .thenReturn(Optional.of(shop));
        lenient().when(productRepository.findLockedByIdAndShopId(PRODUCT_ID, SHOP_ID))
                .thenReturn(Optional.of(product));
        lenient().when(transactionRepository.saveAndFlush(any(InventoryTransaction.class))).thenAnswer(invocation -> {
            InventoryTransaction transaction = invocation.getArgument(0);
            transaction.setId(101L);
            return transaction;
        });
    }

    @Test
    void addsStockWithReasonAndPessimisticLock() {
        var response = service.addStock(USER_ID, SHOP_ID, PRODUCT_ID, 4, "Received shipment");

        assertThat(response.stockQuantity()).isEqualTo(14);
        assertThat(product.getStockQuantity()).isEqualTo(14);
        verify(productRepository).findLockedByIdAndShopId(PRODUCT_ID, SHOP_ID);
        ArgumentCaptor<InventoryTransaction> captor = ArgumentCaptor.forClass(InventoryTransaction.class);
        verify(transactionRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getTransactionType()).isEqualTo("STOCK_IN");
        assertThat(captor.getValue().getPreviousStock()).isEqualTo(10);
        assertThat(captor.getValue().getNewStock()).isEqualTo(14);
        assertThat(captor.getValue().getRemarks()).isEqualTo("Received shipment");
        verify(stockAlertRepository, never()).saveAndFlush(any());
    }

    @Test
    void preventsNegativeStockAndInvalidQuantity() {
        assertThatThrownBy(() -> service.reduceStock(USER_ID, SHOP_ID, PRODUCT_ID, 11, "Correction"))
                .isInstanceOf(ApiException.class)
                .hasMessage("Stock reduction cannot exceed the current stock quantity");
        assertThatThrownBy(() -> service.addStock(USER_ID, SHOP_ID, PRODUCT_ID, 0, "Empty"))
                .isInstanceOf(ApiException.class)
                .hasMessage("Quantity must be positive and a reason is required");
        assertThat(product.getStockQuantity()).isEqualTo(10);
        verify(transactionRepository, never()).saveAndFlush(any());
    }

    @Test
    void manualCorrectionIsRecordedAndNeverAllowsNegativeTarget() {
        var response = service.adjustStock(USER_ID, SHOP_ID, PRODUCT_ID, 7, "Physical count correction");

        assertThat(response.stockQuantity()).isEqualTo(7);
        ArgumentCaptor<InventoryTransaction> captor = ArgumentCaptor.forClass(InventoryTransaction.class);
        verify(transactionRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getTransactionType()).isEqualTo("ADJUSTMENT");
        assertThat(captor.getValue().getQuantity()).isEqualTo(3);
        assertThat(captor.getValue().getRemarks()).isEqualTo("Physical count correction");
        assertThatThrownBy(() -> service.adjustStock(USER_ID, SHOP_ID, PRODUCT_ID, -1, "Invalid"))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void sendsOneLowStockAlertOnThresholdCrossingAndDoesNotRepeatWhileStillLow() {
        product.setStockQuantity(6);
        when(stockAlertRepository.existsByEventKey(anyString())).thenReturn(false);
        when(stockAlertRepository.saveAndFlush(any(StockAlertLog.class))).thenAnswer(invocation -> {
            StockAlertLog alert = invocation.getArgument(0);
            alert.setId(200L);
            return alert;
        });
        when(emailLogRepository.saveAndFlush(any(EmailNotificationLog.class))).thenAnswer(invocation -> {
            EmailNotificationLog log = invocation.getArgument(0);
            log.setId(300L);
            return log;
        });

        service.reduceStock(USER_ID, SHOP_ID, PRODUCT_ID, 2, "Sales");
        service.reduceStock(USER_ID, SHOP_ID, PRODUCT_ID, 1, "Damaged item");

        ArgumentCaptor<StockAlertLog> alertCaptor = ArgumentCaptor.forClass(StockAlertLog.class);
        verify(stockAlertRepository, times(1)).saveAndFlush(alertCaptor.capture());
        assertThat(alertCaptor.getValue().getAlertType()).isEqualTo("LOW_STOCK");
        assertThat(alertCaptor.getValue().getPreviousStock()).isEqualTo(6);
        assertThat(alertCaptor.getValue().getCurrentStock()).isEqualTo(4);
        verify(emailLogRepository, times(1)).saveAndFlush(any(EmailNotificationLog.class));
        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue()).isInstanceOf(StockAlertEmailEvent.class);
        assertThat(((StockAlertEmailEvent) eventCaptor.getValue()).templateName()).isEqualTo("low-stock.html");
    }

    @Test
    void zeroStockChangesStatusAndCreatesOutOfStockAlert() {
        product.setStockQuantity(2);
        when(stockAlertRepository.existsByEventKey(anyString())).thenReturn(false);
        when(stockAlertRepository.saveAndFlush(any(StockAlertLog.class))).thenAnswer(invocation -> {
            StockAlertLog alert = invocation.getArgument(0);
            alert.setId(201L);
            return alert;
        });
        when(emailLogRepository.saveAndFlush(any(EmailNotificationLog.class))).thenAnswer(invocation -> {
            EmailNotificationLog log = invocation.getArgument(0);
            log.setId(301L);
            return log;
        });

        var response = service.reduceStock(USER_ID, SHOP_ID, PRODUCT_ID, 2, "Sold last units");

        assertThat(response.stockQuantity()).isZero();
        assertThat(response.productStatus()).isEqualTo("OUT_OF_STOCK");
        verify(stockAlertRepository).saveAndFlush(argThat(alert ->
                alert.getAlertType().equals("OUT_OF_STOCK") && alert.getCurrentStock() == 0));
        verify(emailLogRepository).saveAndFlush(argThat(log ->
                log.getNotificationType().equals("OUT_OF_STOCK")
                        && log.getDeliveryStatus().equals("PENDING")));
    }

    @Test
    void increasingMinimumThresholdCanTriggerLowStockAlert() {
        product.setStockQuantity(8);
        when(stockAlertRepository.existsByEventKey(anyString())).thenReturn(false);
        when(stockAlertRepository.saveAndFlush(any(StockAlertLog.class))).thenAnswer(invocation -> {
            StockAlertLog alert = invocation.getArgument(0);
            alert.setId(202L);
            return alert;
        });
        when(emailLogRepository.saveAndFlush(any(EmailNotificationLog.class))).thenAnswer(invocation -> {
            EmailNotificationLog log = invocation.getArgument(0);
            log.setId(302L);
            return log;
        });

        var response = service.setMinimumStockLevel(USER_ID, SHOP_ID, PRODUCT_ID, 10);

        assertThat(response.minimumStockLevel()).isEqualTo(10);
        verify(stockAlertRepository).saveAndFlush(argThat(alert -> alert.getAlertType().equals("LOW_STOCK")));
    }

    @Test
    void refusesProductsOutsideOwnedShop() {
        when(shopRepository.findByIdAndShopkeeper_Id(SHOP_ID, shopkeeper.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.addStock(USER_ID, SHOP_ID, PRODUCT_ID, 1, "Restock"))
                .isInstanceOf(ApiException.class)
                .hasMessage("Shop not found");
        verify(productRepository, never()).findLockedByIdAndShopId(anyLong(), anyLong());
    }
}
