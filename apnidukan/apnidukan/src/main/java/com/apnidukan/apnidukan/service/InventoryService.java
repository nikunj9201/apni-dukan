package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.dto.response.InventoryTransactionResponse;
import com.apnidukan.apnidukan.dto.response.StockUpdateResponse;
import com.apnidukan.apnidukan.entity.EmailNotificationLog;
import com.apnidukan.apnidukan.entity.InventoryTransaction;
import com.apnidukan.apnidukan.entity.Product;
import com.apnidukan.apnidukan.entity.Shop;
import com.apnidukan.apnidukan.entity.Shopkeeper;
import com.apnidukan.apnidukan.entity.StockAlertLog;
import com.apnidukan.apnidukan.enums.ProductStatus;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.notification.StockAlertEmailEvent;
import com.apnidukan.apnidukan.repository.EmailNotificationLogRepository;
import com.apnidukan.apnidukan.repository.InventoryTransactionRepository;
import com.apnidukan.apnidukan.repository.ProductRepository;
import com.apnidukan.apnidukan.repository.ShopRepository;
import com.apnidukan.apnidukan.repository.ShopkeeperRepository;
import com.apnidukan.apnidukan.repository.StockAlertLogRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

@Service
public class InventoryService {
    private final ProductRepository productRepository;
    private final ShopRepository shopRepository;
    private final ShopkeeperRepository shopkeeperRepository;
    private final InventoryTransactionRepository transactionRepository;
    private final StockAlertLogRepository stockAlertRepository;
    private final EmailNotificationLogRepository emailLogRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final EntityManager entityManager;

    public InventoryService(ProductRepository productRepository, ShopRepository shopRepository,
                            ShopkeeperRepository shopkeeperRepository,
                            InventoryTransactionRepository transactionRepository,
                            StockAlertLogRepository stockAlertRepository,
                            EmailNotificationLogRepository emailLogRepository,
                            ApplicationEventPublisher eventPublisher, EntityManager entityManager) {
        this.productRepository = productRepository;
        this.shopRepository = shopRepository;
        this.shopkeeperRepository = shopkeeperRepository;
        this.transactionRepository = transactionRepository;
        this.stockAlertRepository = stockAlertRepository;
        this.emailLogRepository = emailLogRepository;
        this.eventPublisher = eventPublisher;
        this.entityManager = entityManager;
    }

    @Transactional
    public StockUpdateResponse addStock(Long userId, Long shopId, Long productId, int quantity, String reason) {
        validateQuantity(quantity, reason);
        Product product = findOwnedProductForUpdate(userId, shopId, productId);
        int previous = product.getStockQuantity();
        int next = safeAdd(previous, quantity);
        return persistStockChange(product, previous, next, product.getMinimumStockLevel(),
                product.getMinimumStockLevel(), "STOCK_IN", quantity, reason);
    }

    @Transactional
    public StockUpdateResponse reduceStock(Long userId, Long shopId, Long productId, int quantity, String reason) {
        validateQuantity(quantity, reason);
        Product product = findOwnedProductForUpdate(userId, shopId, productId);
        int previous = product.getStockQuantity();
        if (quantity > previous) {
            throw new ApiException(HttpStatus.CONFLICT, "INSUFFICIENT_STOCK",
                    "Stock reduction cannot exceed the current stock quantity");
        }
        return persistStockChange(product, previous, previous - quantity, product.getMinimumStockLevel(),
                product.getMinimumStockLevel(), "STOCK_OUT", quantity, reason);
    }

    @Transactional
    public StockUpdateResponse adjustStock(Long userId, Long shopId, Long productId,
                                          int targetStock, String reason) {
        if (targetStock < 0 || reason == null || reason.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STOCK_ADJUSTMENT",
                    "Target stock must be non-negative and a reason is required");
        }
        Product product = findOwnedProductForUpdate(userId, shopId, productId);
        int previous = product.getStockQuantity();
        if (previous == targetStock) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "NO_STOCK_CHANGE",
                    "Manual stock correction must change the stock quantity");
        }
        long difference = Math.abs((long) targetStock - previous);
        if (difference > Integer.MAX_VALUE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STOCK_QUANTITY",
                    "Stock difference exceeds the supported quantity range");
        }
        return persistStockChange(product, previous, targetStock, product.getMinimumStockLevel(),
                product.getMinimumStockLevel(), "ADJUSTMENT", (int) difference, reason);
    }

    @Transactional
    public StockUpdateResponse setMinimumStockLevel(Long userId, Long shopId, Long productId,
                                                    int minimumStockLevel) {
        if (minimumStockLevel < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_MINIMUM_STOCK_LEVEL",
                    "Minimum stock level cannot be negative");
        }
        Product product = findOwnedProductForUpdate(userId, shopId, productId);
        int oldMinimum = product.getMinimumStockLevel();
        int stock = product.getStockQuantity();
        product.setMinimumStockLevel(minimumStockLevel);
        productRepository.save(product);
        if (stock > 0 && stock > oldMinimum && stock <= minimumStockLevel) {
            createAlert(product, "LOW_STOCK", stock, stock,
                    "threshold-" + UUID.randomUUID());
        }
        return response(product);
    }

    @Transactional(readOnly = true)
    public Page<InventoryTransactionResponse> history(Long userId, Long shopId, Long productId,
                                                      int page, int size) {
        findOwnedShop(userId, shopId);
        if (page < 0 || size < 1 || size > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PAGE",
                    "page must be non-negative and size must be between 1 and 100");
        }
        if (productRepository.findByIdAndShop_Id(productId, shopId).isEmpty()) {
            throw productNotFound();
        }
        return transactionRepository.findAllByProduct_IdOrderByCreatedAtDescIdDesc(productId,
                        PageRequest.of(page, size))
                .map(item -> new InventoryTransactionResponse(item.getId(), productId,
                        item.getTransactionType(), item.getQuantity(), item.getPreviousStock(),
                        item.getNewStock(), item.getRemarks(), item.getCreatedAt()));
    }

    @Transactional
    public void initializeProductStock(Product product, int initialStock, int minimumStockLevel) {
        Product lockedProduct = productRepository.findLockedByIdAndShopId(product.getId(),
                        product.getShop().getId())
                .orElseThrow(this::productNotFound);
        lockedProduct.setMinimumStockLevel(minimumStockLevel);
        lockedProduct.setStockQuantity(initialStock);
        if (initialStock == 0 && !ProductStatus.INACTIVE.name().equals(lockedProduct.getProductStatus())) {
            lockedProduct.setProductStatus(ProductStatus.OUT_OF_STOCK.name());
        }

        if (initialStock > 0) {
            saveTransaction(lockedProduct, "STOCK_IN", initialStock, 0, initialStock,
                    "Initial product stock");
        }
    }

    @Transactional
    public void reserveForOrder(Map<Long, Integer> quantitiesByProductId, Long orderId) {
        if (quantitiesByProductId.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_ORDER", "An order must contain products");
        }
        var productIds = quantitiesByProductId.keySet().stream().sorted().toList();
        var products = productRepository.findLockedByIdsOrderById(productIds);
        if (products.size() != productIds.size()) {
            throw productNotFound();
        }
        products.forEach(product -> entityManager.refresh(product, LockModeType.PESSIMISTIC_WRITE));
        for (Product product : products) {
            Integer quantity = quantitiesByProductId.get(product.getId());
            if (quantity == null || quantity <= 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ORDER_QUANTITY",
                        "Order quantities must be positive");
            }
            if (quantity > product.getStockQuantity()) {
                throw new ApiException(HttpStatus.CONFLICT, "INSUFFICIENT_STOCK",
                        "Product " + product.getProductName() + " no longer has the requested stock");
            }
            int previous = product.getStockQuantity();
            int next = previous - quantity;
            product.setStockQuantity(next);
            if (next == 0 && !ProductStatus.INACTIVE.name().equals(product.getProductStatus())
                    && !ProductStatus.DISCONTINUED.name().equals(product.getProductStatus())) {
                product.setProductStatus(ProductStatus.OUT_OF_STOCK.name());
            }
            productRepository.save(product);
            InventoryTransaction transaction = saveTransaction(product, "SALE", quantity, previous, next,
                    "Reserved for order " + orderId, "ORDER", orderId);
            processAlerts(product, previous, next, product.getMinimumStockLevel(),
                    product.getMinimumStockLevel(), transaction.getId());
        }
    }

    @Transactional
    public void restoreOrderStock(Map<Long, Integer> quantitiesByProductId, Long orderId, String reason) {
        var productIds = quantitiesByProductId.keySet().stream().sorted().toList();
        var products = productRepository.findLockedByIdsOrderById(productIds);
        if (products.size() != productIds.size()) {
            throw productNotFound();
        }
        products.forEach(product -> entityManager.refresh(product, LockModeType.PESSIMISTIC_WRITE));
        for (Product product : products) {
            int quantity = quantitiesByProductId.get(product.getId());
            if (quantity <= 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ORDER_QUANTITY",
                        "Order quantities must be positive");
            }
            int previous = product.getStockQuantity();
            int next = safeAdd(previous, quantity);
            product.setStockQuantity(next);
            if (next > 0 && ProductStatus.OUT_OF_STOCK.name().equals(product.getProductStatus())) {
                product.setProductStatus(ProductStatus.ACTIVE.name());
            }
            productRepository.save(product);
            saveTransaction(product, "RETURN", quantity, previous, next,
                    reason + " (order " + orderId + ")", "ORDER", orderId);
        }
    }

    private StockUpdateResponse persistStockChange(Product product, int previous, int next,
                                                   int previousMinimum, int currentMinimum,
                                                   String type, int quantity, String reason) {
        product.setStockQuantity(next);
        if (next == 0 && !ProductStatus.INACTIVE.name().equals(product.getProductStatus())
                && !ProductStatus.DISCONTINUED.name().equals(product.getProductStatus())) {
            product.setProductStatus(ProductStatus.OUT_OF_STOCK.name());
        } else if (next > 0 && ProductStatus.OUT_OF_STOCK.name().equals(product.getProductStatus())) {
            product.setProductStatus(ProductStatus.ACTIVE.name());
        }
        productRepository.save(product);
        InventoryTransaction transaction = saveTransaction(product, type, quantity, previous, next, reason,
                null, null);
        processAlerts(product, previous, next, previousMinimum, currentMinimum, transaction.getId());
        return response(product);
    }

    private InventoryTransaction saveTransaction(Product product, String type, int quantity,
                                                 int previous, int next, String reason) {
        return saveTransaction(product, type, quantity, previous, next, reason, null, null);
    }

    private InventoryTransaction saveTransaction(Product product, String type, int quantity,
                                                 int previous, int next, String reason,
                                                 String referenceType, Long referenceId) {
        InventoryTransaction transaction = new InventoryTransaction();
        transaction.setProduct(product);
        transaction.setTransactionType(type);
        transaction.setQuantity(quantity);
        transaction.setPreviousStock(previous);
        transaction.setNewStock(next);
        transaction.setRemarks(reason.trim());
        transaction.setReferenceType(referenceType);
        transaction.setReferenceId(referenceId);
        return transactionRepository.saveAndFlush(transaction);
    }

    private void processAlerts(Product product, int previous, int current,
                               int previousMinimum, int currentMinimum, Long transactionId) {
        if (previous > 0 && current == 0) {
            createAlert(product, "OUT_OF_STOCK", previous, current, "transaction-" + transactionId);
        }
        if (current > 0 && previous > previousMinimum && current <= currentMinimum) {
            createAlert(product, "LOW_STOCK", previous, current, "transaction-" + transactionId);
        }
    }

    private void createAlert(Product product, String type, int previous, int current, String eventSuffix) {
        String eventKey = "product-" + product.getId() + ":" + type + ":" + eventSuffix;
        if (stockAlertRepository.existsByEventKey(eventKey)) {
            return;
        }
        StockAlertLog alert = new StockAlertLog();
        alert.setProduct(product);
        alert.setShop(product.getShop());
        alert.setAlertType(type);
        alert.setPreviousStock(previous);
        alert.setCurrentStock(current);
        alert.setEventKey(eventKey);
        alert.setEmailSent(false);
        alert = stockAlertRepository.saveAndFlush(alert);

        Shopkeeper owner = product.getShop().getShopkeeper();
        String email = owner.getUser().getEmail();
        if (email == null || email.isBlank()) {
            return;
        }
        String subject = type.equals("OUT_OF_STOCK")
                ? "Product out of stock: " + product.getProductName()
                : "Low stock alert: " + product.getProductName();
        String typeConstant = type;
        EmailNotificationLog notification = new EmailNotificationLog();
        notification.setRecipientEmail(email);
        notification.setNotificationType(typeConstant);
        notification.setSubject(subject);
        notification.setDeliveryStatus("PENDING");
        notification.setReferenceType("STOCK_ALERT");
        notification.setReferenceId(alert.getId());
        notification.setIdempotencyKey("stock-alert-" + alert.getId());
        notification = emailLogRepository.saveAndFlush(notification);

        String message = "Product: " + product.getProductName() + " | Shop: "
                + product.getShop().getShopName() + " | Current stock: " + current
                + " | Minimum stock level: " + product.getMinimumStockLevel();
        eventPublisher.publishEvent(new StockAlertEmailEvent(alert.getId(), notification.getId(), email,
                subject, type.equals("OUT_OF_STOCK") ? "out-of-stock.html" : "low-stock.html",
                owner.getUser().getFullName(), message, typeConstant));
    }

    private Product findOwnedProductForUpdate(Long userId, Long shopId, Long productId) {
        findOwnedShop(userId, shopId);
        return productRepository.findLockedByIdAndShopId(productId, shopId)
                .orElseThrow(this::productNotFound);
    }

    private Shop findOwnedShop(Long userId, Long shopId) {
        Shopkeeper owner = shopkeeperRepository.findByUser_Id(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "SHOPKEEPER_PROFILE_REQUIRED",
                        "A shopkeeper profile is required"));
        return shopRepository.findByIdAndShopkeeper_Id(shopId, owner.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SHOP_NOT_FOUND", "Shop not found"));
    }

    private int safeAdd(int current, int addition) {
        try {
            return Math.addExact(current, addition);
        } catch (ArithmeticException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STOCK_QUANTITY",
                    "Stock quantity exceeds the supported range");
        }
    }

    private void validateQuantity(int quantity, String reason) {
        if (quantity <= 0 || reason == null || reason.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STOCK_QUANTITY",
                    "Quantity must be positive and a reason is required");
        }
    }

    private StockUpdateResponse response(Product product) {
        return new StockUpdateResponse(product.getId(), product.getStockQuantity(),
                product.getMinimumStockLevel(), product.getProductStatus());
    }

    private ApiException productNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "Product not found");
    }
}
