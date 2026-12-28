package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.dto.request.ProductRequest;
import com.apnidukan.apnidukan.entity.Product;
import com.apnidukan.apnidukan.entity.ProductCategory;
import com.apnidukan.apnidukan.entity.Shop;
import com.apnidukan.apnidukan.entity.Shopkeeper;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.repository.ProductCategoryRepository;
import com.apnidukan.apnidukan.repository.ProductImageRepository;
import com.apnidukan.apnidukan.repository.ProductRepository;
import com.apnidukan.apnidukan.repository.ShopRepository;
import com.apnidukan.apnidukan.repository.ShopkeeperRepository;
import com.apnidukan.apnidukan.service.ProductService;
import com.apnidukan.apnidukan.service.InventoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import com.apnidukan.apnidukan.repository.ProductRepository.NearbyProductProjection;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductServiceTests {
    private static final long USER_ID = 44L;
    private static final long SHOP_ID = 27L;
    private static final long PRODUCT_ID = 6L;

    @Mock private ProductRepository productRepository;
    @Mock private ProductCategoryRepository categoryRepository;
    @Mock private ProductImageRepository imageRepository;
    @Mock private ShopRepository shopRepository;
    @Mock private ShopkeeperRepository shopkeeperRepository;
    @Mock private InventoryService inventoryService;

    private ProductService service;
    private Shop shop;
    private ProductCategory category;
    private Shopkeeper owner;

    @BeforeEach
    void setUp() {
        service = new ProductService(productRepository, categoryRepository, imageRepository,
                shopRepository, shopkeeperRepository, inventoryService);
        owner = new Shopkeeper();
        owner.setId(3L);
        shop = new Shop();
        shop.setId(SHOP_ID);
        shop.setShopkeeper(owner);
        shop.setApprovalStatus("APPROVED");
        category = new ProductCategory();
        category.setId(8L);
        category.setName("Milk");
        category.setActive(true);
    }

    @Test
    void shopOwnerCanCreateProductAndIdenticalNamesRemainShopScoped() {
        prepareOwnerShop();
        when(categoryRepository.findByIdAndActiveTrue(8L)).thenReturn(Optional.of(category));
        when(productRepository.saveAndFlush(any(Product.class))).thenAnswer(invocation -> {
            Product product = invocation.getArgument(0);
            product.setId(PRODUCT_ID);
            return product;
        });
        doAnswer(invocation -> {
            Product product = invocation.getArgument(0);
            product.setStockQuantity(invocation.getArgument(1));
            product.setMinimumStockLevel(invocation.getArgument(2));
            return null;
        }).when(inventoryService).initializeProductStock(any(Product.class), anyInt(), anyInt());

        var response = service.create(USER_ID, SHOP_ID, request("Milk 500 ml", "30.00"));

        assertThat(response.productId()).isEqualTo(PRODUCT_ID);
        assertThat(response.shopId()).isEqualTo(SHOP_ID);
        assertThat(response.productName()).isEqualTo("Milk 500 ml");
        assertThat(response.sellingPrice()).isEqualByComparingTo("30.00");
        verify(inventoryService).initializeProductStock(any(Product.class), eq(12), eq(4));
        verify(productRepository).saveAndFlush(argThat(product -> product.getShop() == shop
                && product.getCategory() == category));
    }

    @Test
    void sameProductNameAtDifferentShopsRemainsSeparatelyPricedInPublicCatalogs() {
        Shop secondShop = new Shop();
        secondShop.setId(SHOP_ID + 1);
        secondShop.setApprovalStatus("APPROVED");
        Product first = catalogProduct(PRODUCT_ID, shop, "30.00");
        Product second = catalogProduct(PRODUCT_ID + 1, secondShop, "32.00");
        when(shopRepository.findPublicById(SHOP_ID)).thenReturn(Optional.of(shop));
        when(shopRepository.findPublicById(SHOP_ID + 1)).thenReturn(Optional.of(secondShop));
        when(productRepository.findPublicShopProducts(eq(SHOP_ID), isNull(), isNull(), any()))
                .thenReturn(new PageImpl<>(List.of(first)));
        when(productRepository.findPublicShopProducts(eq(SHOP_ID + 1), isNull(), isNull(), any()))
                .thenReturn(new PageImpl<>(List.of(second)));
        when(imageRepository.findAllByProduct_IdInOrderByProduct_IdAscPrimaryDescDisplayOrderAscIdAsc(anyList()))
                .thenReturn(List.of());

        var firstListing = service.listPublicShopProducts(SHOP_ID, null, null, "name", 0, 20)
                .getContent().get(0);
        var secondListing = service.listPublicShopProducts(SHOP_ID + 1, null, null, "name", 0, 20)
                .getContent().get(0);

        assertThat(firstListing.productName()).isEqualTo(secondListing.productName());
        assertThat(firstListing.sellingPrice()).isEqualByComparingTo("30.00");
        assertThat(secondListing.sellingPrice()).isEqualByComparingTo("32.00");
    }

    @Test
    void rejectsProductCreateWhenShopIsNotOwned() {
        when(shopkeeperRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(owner));
        when(shopRepository.findByIdAndShopkeeper_Id(SHOP_ID, owner.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(USER_ID, SHOP_ID, request("Milk", "20.00")))
                .isInstanceOf(ApiException.class)
                .hasMessage("Shop not found");
        verify(productRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsProductCreateForUnapprovedOrSuspendedShop() {
        shop.setApprovalStatus("SUSPENDED");
        prepareOwnerShop();

        assertThatThrownBy(() -> service.create(USER_ID, SHOP_ID, request("Milk", "20.00")))
                .isInstanceOf(ApiException.class)
                .hasMessage("Products can only be published for approved shops");
        verify(categoryRepository, never()).findByIdAndActiveTrue(anyLong());
    }

    @Test
    void rejectsSellingPriceAboveMrpBeforeSaving() {
        prepareOwnerShop();
        when(categoryRepository.findByIdAndActiveTrue(8L)).thenReturn(Optional.of(category));

        assertThatThrownBy(() -> service.create(USER_ID, SHOP_ID, request("Milk", "31.00")))
                .isInstanceOf(ApiException.class)
                .hasMessage("sellingPrice must not be greater than mrp");
        verify(productRepository, never()).saveAndFlush(any());
    }

    @Test
    void productUpdateCannotBypassInventoryStockAndThresholdManagement() {
        prepareOwnerShop();
        Product product = catalogProduct(PRODUCT_ID, shop, "25.00");
        product.setStockQuantity(11);
        product.setMinimumStockLevel(4);
        when(productRepository.findByIdAndShop_Id(PRODUCT_ID, SHOP_ID)).thenReturn(Optional.of(product));
        when(categoryRepository.findByIdAndActiveTrue(8L)).thenReturn(Optional.of(category));

        assertThatThrownBy(() -> service.update(USER_ID, SHOP_ID, PRODUCT_ID,
                request("Updated", "25.00")))
                .isInstanceOf(ApiException.class)
                .hasMessage("Update stock and minimum stock level through inventory management APIs");
        verify(productRepository, never()).saveAndFlush(any());
    }

    @Test
    void updatesProductOnlyWithinItsShopAndPreservesImageRows() {
        prepareOwnerShop();
        Product product = new Product();
        product.setId(PRODUCT_ID);
        product.setShop(shop);
        product.setCategory(category);
        product.setProductName("Old Name");
        product.setStockQuantity(12);
        product.setMinimumStockLevel(4);
        when(productRepository.findByIdAndShop_Id(PRODUCT_ID, SHOP_ID)).thenReturn(Optional.of(product));
        when(categoryRepository.findByIdAndActiveTrue(8L)).thenReturn(Optional.of(category));
        when(productRepository.saveAndFlush(product)).thenReturn(product);
        when(imageRepository.findAllByProduct_IdInOrderByProduct_IdAscPrimaryDescDisplayOrderAscIdAsc(
                List.of(PRODUCT_ID))).thenReturn(List.of());

        var response = service.update(USER_ID, SHOP_ID, PRODUCT_ID, request("Updated Name", "25.00"));

        assertThat(response.productName()).isEqualTo("Updated Name");
        assertThat(product.getShop()).isSameAs(shop);
        verify(imageRepository, never()).deleteAll(anyIterable());
    }

    @Test
    void deactivationIsSoftAndPublicProductSearchValidatesCoordinatesAndPriceRange() {
        prepareOwnerShop();
        Product product = new Product();
        product.setShop(shop);
        product.setProductStatus("ACTIVE");
        when(productRepository.findByIdAndShop_Id(PRODUCT_ID, SHOP_ID)).thenReturn(Optional.of(product));

        service.deactivate(USER_ID, SHOP_ID, PRODUCT_ID);
        assertThat(product.getProductStatus()).isEqualTo("INACTIVE");

        assertThatThrownBy(() -> service.findNearby(91, 73, 1, null, null,
                null, null, "distance", 0, 20))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Latitude");
        assertThatThrownBy(() -> service.findNearby(18, 73, 1, null, null,
                new BigDecimal("50"), new BigDecimal("10"), "distance", 0, 20))
                .isInstanceOf(ApiException.class)
                .hasMessage("Prices must be non-negative and minPrice must not exceed maxPrice");
        verify(productRepository, never()).findNearby(anyDouble(), anyDouble(), anyDouble(), anyDouble(),
                anyDouble(), anyDouble(), anyDouble(), anyBoolean(), any(), any(), any(), any(), anyString(), any());
    }

    @Test
    void nearbySearchUsesDatabasePagingAndPassesPriceAndCategoryFilters() {
        when(productRepository.findNearby(anyDouble(), anyDouble(), anyDouble(), anyDouble(), anyDouble(),
                anyDouble(), anyDouble(), anyBoolean(), any(), any(), any(), any(), anyString(), any()))
                .thenReturn(Page.empty());

        Page<?> result = service.findNearby(18.52, 73.85, 1.0, "milk", 8L,
                new BigDecimal("10"), new BigDecimal("50"), "price", 1, 10);

        assertThat(result.getContent()).isEmpty();
        verify(productRepository).findNearby(eq(18.52), eq(73.85), eq(1.0), anyDouble(), anyDouble(),
                anyDouble(), anyDouble(), anyBoolean(), eq("milk"), eq(8L),
                eq(new BigDecimal("10")), eq(new BigDecimal("50")), eq("price"),
                argThat(pageable -> pageable.getPageNumber() == 1 && pageable.getPageSize() == 10
                        && pageable.getSort().isUnsorted()));
    }

    @Test
    void nearbySearchReturnsSeparateProductsFromMultipleShopsAndTheirDeliveryFlags() {
        NearbyProductProjection deliverable = nearbyProjection(60L, SHOP_ID, "30.00", true);
        NearbyProductProjection outsideDeliveryRadius = nearbyProjection(61L, SHOP_ID + 1, "32.00", false);
        when(productRepository.findNearby(anyDouble(), anyDouble(), anyDouble(), anyDouble(), anyDouble(),
                anyDouble(), anyDouble(), anyBoolean(), any(), any(), any(), any(), anyString(), any()))
                .thenReturn(new PageImpl<>(List.of(deliverable, outsideDeliveryRadius)));
        when(imageRepository.findAllByProduct_IdInOrderByProduct_IdAscPrimaryDescDisplayOrderAscIdAsc(
                List.of(60L, 61L))).thenReturn(List.of());

        var matches = service.findNearby(18.52, 73.85, 1, "Milk", null,
                null, null, "distance", 0, 20).getContent();

        assertThat(matches).hasSize(2);
        assertThat(matches).extracting("productName").containsExactly("Milk 500 ml", "Milk 500 ml");
        assertThat(matches).extracting("sellingPrice").containsExactly(
                new BigDecimal("30.00"), new BigDecimal("32.00"));
        assertThat(matches).extracting("shopId").containsExactly(SHOP_ID, SHOP_ID + 1);
        assertThat(matches).extracting("deliverable").containsExactly(true, false);
    }

    private void prepareOwnerShop() {
        when(shopkeeperRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(owner));
        when(shopRepository.findByIdAndShopkeeper_Id(SHOP_ID, owner.getId())).thenReturn(Optional.of(shop));
    }

    private ProductRequest request(String name, String sellingPrice) {
        return new ProductRequest(name, "Fresh milk", "Brand", "SKU-1", "BAR-1",
                8L, new BigDecimal("30.00"), new BigDecimal(sellingPrice), "500 ml",
                "ACTIVE", 12, 4);
    }

    private Product catalogProduct(Long id, Shop productShop, String price) {
        Product product = new Product();
        product.setId(id);
        product.setShop(productShop);
        product.setCategory(category);
        product.setProductName("Amul Milk 500 ml");
        product.setMrp(new BigDecimal("35.00"));
        product.setSellingPrice(new BigDecimal(price));
        product.setProductStatus("ACTIVE");
        return product;
    }

    private NearbyProductProjection nearbyProjection(Long productId, Long nearbyShopId, String price,
                                                     boolean deliverable) {
        NearbyProductProjection projection = mock(NearbyProductProjection.class);
        when(projection.getProductId()).thenReturn(productId);
        when(projection.getProductName()).thenReturn("Milk 500 ml");
        when(projection.getCategory()).thenReturn("Milk");
        when(projection.getMrp()).thenReturn(new BigDecimal("35.00"));
        when(projection.getSellingPrice()).thenReturn(new BigDecimal(price));
        when(projection.getUnit()).thenReturn("500 ml");
        when(projection.getShopId()).thenReturn(nearbyShopId);
        when(projection.getShopName()).thenReturn("Shop " + nearbyShopId);
        when(projection.getShopStatus()).thenReturn("OPEN");
        when(projection.getDeliveryRadiusKm()).thenReturn(new BigDecimal("0.50"));
        when(projection.getDistanceKm()).thenReturn(new BigDecimal("0.30"));
        when(projection.getDeliverable()).thenReturn(deliverable);
        return projection;
    }
}
