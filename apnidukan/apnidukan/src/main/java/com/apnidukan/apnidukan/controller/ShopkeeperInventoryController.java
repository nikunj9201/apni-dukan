package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.request.MinimumStockLevelRequest;
import com.apnidukan.apnidukan.dto.request.StockAdjustmentRequest;
import com.apnidukan.apnidukan.dto.request.StockQuantityRequest;
import com.apnidukan.apnidukan.dto.response.InventoryTransactionResponse;
import com.apnidukan.apnidukan.dto.response.StockUpdateResponse;
import com.apnidukan.apnidukan.security.UserPrincipal;
import com.apnidukan.apnidukan.service.InventoryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@PreAuthorize("hasRole('SHOPKEEPER')")
@RequestMapping("/api/v1/shopkeepers/me/shops/{shopId}/products/{productId}")
public class ShopkeeperInventoryController {
    private final InventoryService inventoryService;

    public ShopkeeperInventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @PostMapping("/stock/add")
    public StockUpdateResponse addStock(@AuthenticationPrincipal UserPrincipal principal,
                                        @PathVariable @Positive Long shopId,
                                        @PathVariable @Positive Long productId,
                                        @Valid @RequestBody StockQuantityRequest request) {
        return inventoryService.addStock(principal.id(), shopId, productId,
                request.quantity(), request.reason());
    }

    @PostMapping("/stock/reduce")
    public StockUpdateResponse reduceStock(@AuthenticationPrincipal UserPrincipal principal,
                                           @PathVariable @Positive Long shopId,
                                           @PathVariable @Positive Long productId,
                                           @Valid @RequestBody StockQuantityRequest request) {
        return inventoryService.reduceStock(principal.id(), shopId, productId,
                request.quantity(), request.reason());
    }

    @PostMapping("/stock/adjust")
    public StockUpdateResponse adjustStock(@AuthenticationPrincipal UserPrincipal principal,
                                           @PathVariable @Positive Long shopId,
                                           @PathVariable @Positive Long productId,
                                           @Valid @RequestBody StockAdjustmentRequest request) {
        return inventoryService.adjustStock(principal.id(), shopId, productId,
                request.stockQuantity(), request.reason());
    }

    @PatchMapping("/minimum-stock-level")
    public StockUpdateResponse updateMinimumStockLevel(@AuthenticationPrincipal UserPrincipal principal,
                                                       @PathVariable @Positive Long shopId,
                                                       @PathVariable @Positive Long productId,
                                                       @Valid @RequestBody MinimumStockLevelRequest request) {
        return inventoryService.setMinimumStockLevel(principal.id(), shopId, productId,
                request.minimumStockLevel());
    }

    @GetMapping("/inventory-transactions")
    public Page<InventoryTransactionResponse> history(@AuthenticationPrincipal UserPrincipal principal,
                                                      @PathVariable @Positive Long shopId,
                                                      @PathVariable @Positive Long productId,
                                                      @RequestParam(defaultValue = "0")
                                                      @PositiveOrZero int page,
                                                      @RequestParam(defaultValue = "20")
                                                      @Positive int size) {
        return inventoryService.history(principal.id(), shopId, productId, page, size);
    }
}
