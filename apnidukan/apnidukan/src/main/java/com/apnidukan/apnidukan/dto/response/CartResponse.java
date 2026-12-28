package com.apnidukan.apnidukan.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record CartResponse(
        Long cartId,
        Long shopId,
        String shopName,
        List<CartItemResponse> items,
        BigDecimal subtotal) {
}
