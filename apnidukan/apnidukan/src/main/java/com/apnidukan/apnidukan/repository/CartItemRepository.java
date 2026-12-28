package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.CartItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {
    @EntityGraph(attributePaths = {"product", "product.shop", "product.category"})
    List<CartItem> findAllByCart_IdOrderByIdAsc(Long cartId);

    Optional<CartItem> findByCart_IdAndProduct_Id(Long cartId, Long productId);

    Optional<CartItem> findByIdAndCart_Id(Long itemId, Long cartId);

    void deleteAllByCart_Id(Long cartId);
}
