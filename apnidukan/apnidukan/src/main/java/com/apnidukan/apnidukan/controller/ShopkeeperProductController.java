package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.request.ProductRequest;
import com.apnidukan.apnidukan.dto.request.ProductStatusRequest;
import com.apnidukan.apnidukan.dto.response.ProductResponse;
import com.apnidukan.apnidukan.dto.response.ProductImageResponse;
import com.apnidukan.apnidukan.security.UserPrincipal;
import com.apnidukan.apnidukan.service.ProductImageService;
import com.apnidukan.apnidukan.service.ProductService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Validated
@PreAuthorize("hasRole('SHOPKEEPER')")
@RequestMapping("/api/v1/shopkeepers/me/shops/{shopId}/products")
public class ShopkeeperProductController {
    private final ProductService productService;
    private final ProductImageService productImageService;

    public ShopkeeperProductController(ProductService productService, ProductImageService productImageService) {
        this.productService = productService;
        this.productImageService = productImageService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse create(@AuthenticationPrincipal UserPrincipal principal,
                                  @PathVariable @Positive Long shopId,
                                  @Valid @RequestBody ProductRequest request) {
        return productService.create(principal.id(), shopId, request);
    }

    @PutMapping("/{productId}")
    public ProductResponse update(@AuthenticationPrincipal UserPrincipal principal,
                                  @PathVariable @Positive Long shopId,
                                  @PathVariable @Positive Long productId,
                                  @Valid @RequestBody ProductRequest request) {
        return productService.update(principal.id(), shopId, productId, request);
    }

    @GetMapping
    public Page<ProductResponse> list(@AuthenticationPrincipal UserPrincipal principal,
                                      @PathVariable @Positive Long shopId,
                                      @RequestParam(required = false) @Positive Long categoryId,
                                      @RequestParam(required = false) String status,
                                      @RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) String sortBy,
                                      @RequestParam(defaultValue = "0") @PositiveOrZero int page,
                                      @RequestParam(defaultValue = "20") @Positive int size) {
        return productService.listManagement(principal.id(), shopId, categoryId,
                status, keyword, sortBy, page, size);
    }

    @GetMapping("/{productId}")
    public ProductResponse get(@AuthenticationPrincipal UserPrincipal principal,
                               @PathVariable @Positive Long shopId,
                               @PathVariable @Positive Long productId) {
        return productService.getManagement(principal.id(), shopId, productId);
    }

    @PatchMapping("/{productId}/status")
    public ProductResponse updateStatus(@AuthenticationPrincipal UserPrincipal principal,
                                        @PathVariable @Positive Long shopId,
                                        @PathVariable @Positive Long productId,
                                        @Valid @RequestBody ProductStatusRequest request) {
        return productService.changeAvailability(principal.id(), shopId, productId, request.status());
    }

    @DeleteMapping("/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@AuthenticationPrincipal UserPrincipal principal,
                           @PathVariable @Positive Long shopId,
                           @PathVariable @Positive Long productId) {
        productService.deactivate(principal.id(), shopId, productId);
    }

    @PostMapping("/{productId}/images")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductImageResponse uploadImage(@AuthenticationPrincipal UserPrincipal principal,
                                            @PathVariable @Positive Long shopId,
                                            @PathVariable @Positive Long productId,
                                            @RequestPart("file") MultipartFile file,
                                            @RequestParam(defaultValue = "0") @PositiveOrZero int displayOrder,
                                            @RequestParam(defaultValue = "false") boolean primary) {
        return productImageService.upload(principal.id(), shopId, productId, file, displayOrder, primary);
    }

    @DeleteMapping("/{productId}/images/{imageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteImage(@AuthenticationPrincipal UserPrincipal principal,
                            @PathVariable @Positive Long shopId,
                            @PathVariable @Positive Long productId,
                            @PathVariable @Positive Long imageId) {
        productImageService.delete(principal.id(), shopId, productId, imageId);
    }
}
