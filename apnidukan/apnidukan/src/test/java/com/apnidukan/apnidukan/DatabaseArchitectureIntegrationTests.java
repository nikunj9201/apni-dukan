package com.apnidukan.apnidukan;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import com.apnidukan.apnidukan.service.InventoryService;
import com.apnidukan.apnidukan.exception.ApiException;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class DatabaseArchitectureIntegrationTests {
    private static final String TEST_JWT_SECRET = java.util.Base64.getEncoder()
            .encodeToString("integration-test-key-at-least-32-bytes".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private static final List<String> EXPECTED_TABLES = List.of(
            "users", "roles", "user_roles", "email_otps", "refresh_tokens",
            "customer_profiles", "customer_addresses",
            "shopkeepers", "shop_categories", "shops", "shop_operating_hours",
            "product_categories", "products", "product_images",
            "inventory_transactions", "stock_alert_logs", "carts", "cart_items",
            "orders", "order_items", "order_status_history",
            "payments", "payment_transactions", "payment_settlements", "platform_commissions",
            "subscription_plans", "subscriptions", "email_notification_logs", "audit_logs", "coupons",
            "auth_rate_limit_buckets");

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4.0")
            .withDatabaseName("apni_dukan_db");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("auth.jwt.secret", () -> TEST_JWT_SECRET);
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void flywayCreatesAllExpectedTablesAndRunsThroughVersionNineteen() {
        Integer actualTableCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables "
                        + "WHERE table_schema = DATABASE() AND table_name IN ("
                        + String.join(",", EXPECTED_TABLES.stream().map(name -> "'" + name + "'").toList())
                        + ")",
                Integer.class);
        assertThat(actualTableCount).isEqualTo(EXPECTED_TABLES.size());

        String latestVersion = jdbcTemplate.queryForObject(
                "SELECT version FROM flyway_schema_history WHERE success = TRUE ORDER BY installed_rank DESC LIMIT 1",
                String.class);
        assertThat(latestVersion).isEqualTo("19");

        assertThat(jdbcTemplate.queryForList("""
                SELECT COLUMN_NAME
                FROM information_schema.columns
                WHERE table_schema = DATABASE()
                  AND ((table_name = 'product_images'
                        AND column_name IN ('thumbnail_key', 'medium_key', 'content_type',
                            'file_size', 'width', 'height'))
                    OR (table_name = 'shops'
                        AND column_name IN ('logo_image_key', 'cover_image_key',
                            'logo_thumbnail_key', 'cover_thumbnail_key')))
                """, String.class))
                .contains("thumbnail_key", "medium_key", "content_type", "file_size", "width", "height",
                        "logo_image_key", "cover_image_key", "logo_thumbnail_key", "cover_thumbnail_key");
    }

    @Test
    void migrationsCreateForeignKeysAndEnforceUniqueEmail() {
        Integer foreignKeyCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.referential_constraints "
                        + "WHERE constraint_schema = DATABASE()",
                Integer.class);
        assertThat(foreignKeyCount).isGreaterThan(0);

        jdbcTemplate.update(
                "INSERT INTO users (full_name, email, password_hash) VALUES (?, ?, ?)",
                "Unique Constraint Test", "unique-check@example.test", "not-a-real-password-hash");

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO users (full_name, email, password_hash) VALUES (?, ?, ?)",
                "Duplicate Email Test", "unique-check@example.test", "not-a-real-password-hash"))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void concurrentStockAdditionsSerializeAndPreserveBothTransactions(@Autowired InventoryService inventoryService)
            throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        jdbcTemplate.update("INSERT INTO users (full_name, email, password_hash, account_status, email_verified) "
                        + "VALUES (?, ?, ?, 'ACTIVE', TRUE)",
                "Inventory Owner", "inventory-" + suffix + "@example.test", "not-a-real-password-hash");
        Long userId = jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?",
                Long.class, "inventory-" + suffix + "@example.test");
        jdbcTemplate.update("INSERT INTO shopkeepers (user_id, business_name, verification_status) "
                + "VALUES (?, 'Inventory Test Shopkeeper', 'VERIFIED')", userId);
        Long shopkeeperId = jdbcTemplate.queryForObject("SELECT id FROM shopkeepers WHERE user_id = ?",
                Long.class, userId);
        jdbcTemplate.update("INSERT INTO shop_categories (name, active) VALUES (?, TRUE)",
                "Inventory Category " + suffix);
        Long shopCategoryId = jdbcTemplate.queryForObject("SELECT id FROM shop_categories WHERE name = ?",
                Long.class, "Inventory Category " + suffix);
        jdbcTemplate.update("""
                INSERT INTO shops (shopkeeper_id, shop_category_id, shop_name, contact_number,
                    address, area, city, state, pincode, latitude, longitude, delivery_radius_km,
                    minimum_order_amount, estimated_delivery_minutes, shop_status, approval_status)
                VALUES (?, ?, 'Inventory Test Shop', '9876543210', '1 Main Road', 'Central',
                    'Pune', 'Maharashtra', '411001', 18.5204, 73.8567, 2.00,
                    0.00, 30, 'CLOSED', 'APPROVED')
                """, shopkeeperId, shopCategoryId);
        Long shopId = jdbcTemplate.queryForObject(
                "SELECT id FROM shops WHERE shopkeeper_id = ? AND shop_category_id = ?",
                Long.class, shopkeeperId, shopCategoryId);
        jdbcTemplate.update("INSERT INTO product_categories (name, active) VALUES (?, TRUE)",
                "Inventory Product Category " + suffix);
        Long productCategoryId = jdbcTemplate.queryForObject(
                "SELECT id FROM product_categories WHERE name = ?",
                Long.class, "Inventory Product Category " + suffix);
        jdbcTemplate.update("""
                INSERT INTO products (shop_id, category_id, product_name, sku, mrp, selling_price,
                    stock_quantity, minimum_stock_level, unit, product_status)
                VALUES (?, ?, 'Concurrent Test Item', ?, 10.00, 8.00, 10, 5, 'unit', 'ACTIVE')
                """, shopId, productCategoryId, "SKU-" + suffix);
        Long productId = jdbcTemplate.queryForObject("SELECT id FROM products WHERE sku = ?",
                Long.class, "SKU-" + suffix);

        var executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            var first = executor.submit(() -> {
                ready.countDown();
                start.await();
                inventoryService.addStock(userId, shopId, productId, 1, "Concurrent receipt A");
                return null;
            });
            var second = executor.submit(() -> {
                ready.countDown();
                start.await();
                inventoryService.addStock(userId, shopId, productId, 1, "Concurrent receipt B");
                return null;
            });
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            first.get(20, TimeUnit.SECONDS);
            second.get(20, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }

        Integer stock = jdbcTemplate.queryForObject(
                "SELECT stock_quantity FROM products WHERE id = ?", Integer.class, productId);
        Integer transactionCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM inventory_transactions WHERE product_id = ?",
                Integer.class, productId);
        assertThat(stock).isEqualTo(12);
        assertThat(transactionCount).isEqualTo(2);
    }

    @Test
    void concurrentOrderReservationsCannotOversell(@Autowired InventoryService inventoryService) throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        jdbcTemplate.update("INSERT INTO users (full_name, email, password_hash, account_status, email_verified) "
                        + "VALUES (?, ?, ?, 'ACTIVE', TRUE)",
                "Reservation Owner", "reservation-" + suffix + "@example.test", "not-a-real-password-hash");
        Long userId = jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?",
                Long.class, "reservation-" + suffix + "@example.test");
        jdbcTemplate.update("INSERT INTO shopkeepers (user_id, business_name, verification_status) "
                + "VALUES (?, 'Reservation Shopkeeper', 'VERIFIED')", userId);
        Long shopkeeperId = jdbcTemplate.queryForObject("SELECT id FROM shopkeepers WHERE user_id = ?",
                Long.class, userId);
        jdbcTemplate.update("INSERT INTO shop_categories (name, active) VALUES (?, TRUE)",
                "Reservation Category " + suffix);
        Long shopCategoryId = jdbcTemplate.queryForObject("SELECT id FROM shop_categories WHERE name = ?",
                Long.class, "Reservation Category " + suffix);
        jdbcTemplate.update("""
                INSERT INTO shops (shopkeeper_id, shop_category_id, shop_name, contact_number,
                    address, area, city, state, pincode, latitude, longitude, delivery_radius_km,
                    minimum_order_amount, estimated_delivery_minutes, shop_status, approval_status)
                VALUES (?, ?, 'Reservation Shop', '9876543210', '1 Main Road', 'Central',
                    'Pune', 'Maharashtra', '411001', 18.5204, 73.8567, 2.00,
                    0.00, 30, 'OPEN', 'APPROVED')
                """, shopkeeperId, shopCategoryId);
        Long shopId = jdbcTemplate.queryForObject(
                "SELECT id FROM shops WHERE shopkeeper_id = ? AND shop_category_id = ?",
                Long.class, shopkeeperId, shopCategoryId);
        jdbcTemplate.update("INSERT INTO product_categories (name, active) VALUES (?, TRUE)",
                "Reservation Product Category " + suffix);
        Long productCategoryId = jdbcTemplate.queryForObject(
                "SELECT id FROM product_categories WHERE name = ?",
                Long.class, "Reservation Product Category " + suffix);
        jdbcTemplate.update("""
                INSERT INTO products (shop_id, category_id, product_name, sku, mrp, selling_price,
                    stock_quantity, minimum_stock_level, unit, product_status)
                VALUES (?, ?, 'Reservation Test Item', ?, 10.00, 8.00, 3, 0, 'unit', 'ACTIVE')
                """, shopId, productCategoryId, "RSV-" + suffix);
        Long productId = jdbcTemplate.queryForObject("SELECT id FROM products WHERE sku = ?",
                Long.class, "RSV-" + suffix);

        var executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            var first = executor.submit(() -> tryReserve(inventoryService, productId, 10001L, ready, start));
            var second = executor.submit(() -> tryReserve(inventoryService, productId, 10002L, ready, start));
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            boolean firstReserved = first.get(20, TimeUnit.SECONDS);
            boolean secondReserved = second.get(20, TimeUnit.SECONDS);
            assertThat((firstReserved ? 1 : 0) + (secondReserved ? 1 : 0)).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }

        Integer stock = jdbcTemplate.queryForObject(
                "SELECT stock_quantity FROM products WHERE id = ?", Integer.class, productId);
        Integer saleCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM inventory_transactions WHERE product_id = ? AND transaction_type = 'SALE'",
                Integer.class, productId);
        assertThat(stock).isEqualTo(1);
        assertThat(saleCount).isEqualTo(1);
    }

    private boolean tryReserve(InventoryService inventoryService, Long productId, Long orderId,
                               CountDownLatch ready, CountDownLatch start) throws InterruptedException {
        ready.countDown();
        start.await();
        try {
            inventoryService.reserveForOrder(java.util.Map.of(productId, 2), orderId);
            return true;
        } catch (ApiException exception) {
            return false;
        }
    }
}
