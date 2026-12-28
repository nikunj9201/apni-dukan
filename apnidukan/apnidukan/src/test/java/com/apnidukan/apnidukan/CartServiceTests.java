package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.dto.request.CartItemRequest;
import com.apnidukan.apnidukan.entity.Cart;
import com.apnidukan.apnidukan.entity.CustomerProfile;
import com.apnidukan.apnidukan.entity.Product;
import com.apnidukan.apnidukan.entity.ProductCategory;
import com.apnidukan.apnidukan.entity.Shop;
import com.apnidukan.apnidukan.entity.ShopCategory;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.repository.CartItemRepository;
import com.apnidukan.apnidukan.repository.CartRepository;
import com.apnidukan.apnidukan.repository.CustomerProfileRepository;
import com.apnidukan.apnidukan.repository.ProductRepository;
import com.apnidukan.apnidukan.service.CartService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceTests {
    @Mock private CustomerProfileRepository customerRepository;
    @Mock private CartRepository cartRepository;
    @Mock private CartItemRepository itemRepository;
    @Mock private ProductRepository productRepository;

    private CartService service;

    @BeforeEach
    void setUp() {
        service = new CartService(customerRepository, cartRepository, itemRepository, productRepository);
    }

    @Test
    void rejectsAddingProductFromAnotherShopInsteadOfMixingCart() {
        CustomerProfile customer = customer(10L);
        Cart cart = new Cart();
        cart.setId(50L);
        cart.setCustomer(customer);
        cart.setShop(shop(1L));
        Product product = product(2L, shop(2L));
        when(customerRepository.findLockedByUserId(7L)).thenReturn(Optional.of(customer));
        when(cartRepository.findLockedByCustomerId(10L)).thenReturn(Optional.of(cart));
        when(productRepository.findById(99L)).thenReturn(Optional.of(product));

        ApiException error = assertThrows(ApiException.class,
                () -> service.addItem(7L, new CartItemRequest(99L, 1)));

        assertEquals("CART_SHOP_MISMATCH", error.getCode());
        verify(itemRepository, never()).save(any());
    }

    @Test
    void rejectsCustomerWithoutProfileBeforeAccessingCart() {
        when(customerRepository.findLockedByUserId(8L)).thenReturn(Optional.empty());

        ApiException error = assertThrows(ApiException.class, () -> service.getCart(8L));

        assertEquals("CUSTOMER_PROFILE_NOT_FOUND", error.getCode());
        verify(cartRepository, never()).findLockedByCustomerId(any());
    }

    @Test
    void rejectsAddingMoreThanAvailableStock() {
        CustomerProfile customer = customer(10L);
        Cart cart = new Cart();
        cart.setId(50L);
        cart.setCustomer(customer);
        Product product = product(99L, shop(2L));
        product.setStockQuantity(2);
        when(customerRepository.findLockedByUserId(7L)).thenReturn(Optional.of(customer));
        when(cartRepository.findLockedByCustomerId(10L)).thenReturn(Optional.of(cart));
        when(productRepository.findById(99L)).thenReturn(Optional.of(product));
        when(itemRepository.findByCart_IdAndProduct_Id(50L, 99L)).thenReturn(Optional.empty());

        ApiException error = assertThrows(ApiException.class,
                () -> service.addItem(7L, new CartItemRequest(99L, 3)));

        assertEquals("INSUFFICIENT_STOCK", error.getCode());
        verify(itemRepository, never()).save(any());
    }

    private CustomerProfile customer(Long id) {
        CustomerProfile customer = new CustomerProfile();
        customer.setId(id);
        return customer;
    }

    private Product product(Long id, Shop shop) {
        ProductCategory category = new ProductCategory();
        category.setActive(true);
        Product product = new Product();
        product.setId(id);
        product.setShop(shop);
        product.setCategory(category);
        product.setProductStatus("ACTIVE");
        product.setStockQuantity(5);
        product.setSellingPrice(new BigDecimal("12.50"));
        return product;
    }

    private Shop shop(Long id) {
        ShopCategory category = new ShopCategory();
        category.setActive(true);
        Shop shop = new Shop();
        shop.setId(id);
        shop.setCategory(category);
        shop.setApprovalStatus("APPROVED");
        return shop;
    }
}
