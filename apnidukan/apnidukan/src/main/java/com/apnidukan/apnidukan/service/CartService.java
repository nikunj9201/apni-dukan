package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.dto.request.CartItemRequest;
import com.apnidukan.apnidukan.dto.request.CartQuantityRequest;
import com.apnidukan.apnidukan.dto.response.CartItemResponse;
import com.apnidukan.apnidukan.dto.response.CartResponse;
import com.apnidukan.apnidukan.entity.Cart;
import com.apnidukan.apnidukan.entity.CartItem;
import com.apnidukan.apnidukan.entity.CustomerProfile;
import com.apnidukan.apnidukan.entity.Product;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.repository.CartItemRepository;
import com.apnidukan.apnidukan.repository.CartRepository;
import com.apnidukan.apnidukan.repository.CustomerProfileRepository;
import com.apnidukan.apnidukan.repository.ProductRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class CartService {
    private final CustomerProfileRepository customerRepository;
    private final CartRepository cartRepository;
    private final CartItemRepository itemRepository;
    private final ProductRepository productRepository;

    public CartService(CustomerProfileRepository customerRepository, CartRepository cartRepository,
                       CartItemRepository itemRepository, ProductRepository productRepository) {
        this.customerRepository = customerRepository;
        this.cartRepository = cartRepository;
        this.itemRepository = itemRepository;
        this.productRepository = productRepository;
    }

    @Transactional
    public CartResponse getCart(Long userId) {
        CustomerProfile customer = findCustomerForUpdate(userId);
        Cart cart = getOrCreateCart(customer);
        return toResponse(cart);
    }

    @Transactional
    public CartResponse addItem(Long userId, CartItemRequest request) {
        CustomerProfile customer = findCustomerForUpdate(userId);
        Cart cart = getOrCreateCart(customer);
        Product product = productRepository.findById(request.productId())
                .orElseThrow(this::productNotFound);
        validateAvailable(product);
        if (cart.getShop() != null && !cart.getShop().getId().equals(product.getShop().getId())) {
            throw new ApiException(HttpStatus.CONFLICT, "CART_SHOP_MISMATCH",
                    "Your cart contains products from another shop. Clear the cart before switching shops.");
        }
        CartItem item = itemRepository.findByCart_IdAndProduct_Id(cart.getId(), product.getId())
                .orElseGet(() -> {
                    CartItem newItem = new CartItem();
                    newItem.setCart(cart);
                    newItem.setProduct(product);
                    newItem.setQuantity(0);
                    return newItem;
                });
        int nextQuantity;
        try {
            nextQuantity = Math.addExact(item.getQuantity(), request.quantity());
        } catch (ArithmeticException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_QUANTITY",
                    "Requested quantity exceeds the supported range");
        }
        if (nextQuantity > product.getStockQuantity()) {
            throw new ApiException(HttpStatus.CONFLICT, "INSUFFICIENT_STOCK",
                    "Requested quantity exceeds available stock");
        }
        cart.setShop(product.getShop());
        item.setQuantity(nextQuantity);
        itemRepository.save(item);
        return toResponse(cart);
    }

    @Transactional
    public CartResponse updateItem(Long userId, Long itemId, CartQuantityRequest request) {
        CustomerProfile customer = findCustomerForUpdate(userId);
        Cart cart = getOrCreateCart(customer);
        CartItem item = itemRepository.findByIdAndCart_Id(itemId, cart.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CART_ITEM_NOT_FOUND",
                        "Cart item not found"));
        validateAvailable(item.getProduct());
        if (request.quantity() > item.getProduct().getStockQuantity()) {
            throw new ApiException(HttpStatus.CONFLICT, "INSUFFICIENT_STOCK",
                    "Requested quantity exceeds available stock");
        }
        item.setQuantity(request.quantity());
        itemRepository.save(item);
        return toResponse(cart);
    }

    @Transactional
    public CartResponse removeItem(Long userId, Long itemId) {
        CustomerProfile customer = findCustomerForUpdate(userId);
        Cart cart = getOrCreateCart(customer);
        CartItem item = itemRepository.findByIdAndCart_Id(itemId, cart.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CART_ITEM_NOT_FOUND",
                        "Cart item not found"));
        itemRepository.delete(item);
        clearShopIfEmpty(cart);
        return toResponse(cart);
    }

    @Transactional
    public CartResponse clear(Long userId) {
        CustomerProfile customer = findCustomerForUpdate(userId);
        Cart cart = getOrCreateCart(customer);
        itemRepository.deleteAllByCart_Id(cart.getId());
        cart.setShop(null);
        return toResponse(cart);
    }

    private CustomerProfile findCustomerForUpdate(Long userId) {
        return customerRepository.findLockedByUserId(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CUSTOMER_PROFILE_NOT_FOUND",
                        "Customer profile not found"));
    }

    private Cart getOrCreateCart(CustomerProfile customer) {
        return cartRepository.findLockedByCustomerId(customer.getId()).orElseGet(() -> {
            Cart cart = new Cart();
            cart.setCustomer(customer);
            return cartRepository.saveAndFlush(cart);
        });
    }

    private CartResponse toResponse(Cart cart) {
        List<CartItem> items = itemRepository.findAllByCart_IdOrderByIdAsc(cart.getId());
        List<CartItemResponse> responses = items.stream().map(item -> {
            Product product = item.getProduct();
            BigDecimal lineTotal = product.getSellingPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
            return new CartItemResponse(item.getId(), product.getId(), product.getProductName(),
                    product.getProductStatus(), item.getQuantity(), product.getStockQuantity(),
                    product.getSellingPrice(), lineTotal);
        }).toList();
        BigDecimal subtotal = responses.stream().map(CartItemResponse::totalPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartResponse(cart.getId(), cart.getShop() == null ? null : cart.getShop().getId(),
                cart.getShop() == null ? null : cart.getShop().getShopName(), responses, subtotal);
    }

    private void validateAvailable(Product product) {
        if (!"ACTIVE".equals(product.getProductStatus()) || product.getStockQuantity() <= 0
                || !product.getCategory().isActive()
                || !"APPROVED".equals(product.getShop().getApprovalStatus())
                || !product.getShop().getCategory().isActive()) {
            throw new ApiException(HttpStatus.CONFLICT, "PRODUCT_UNAVAILABLE",
                    "This product is not currently available");
        }
    }

    private void clearShopIfEmpty(Cart cart) {
        if (itemRepository.findAllByCart_IdOrderByIdAsc(cart.getId()).isEmpty()) {
            cart.setShop(null);
        }
    }

    private ApiException productNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "Product not found");
    }
}
