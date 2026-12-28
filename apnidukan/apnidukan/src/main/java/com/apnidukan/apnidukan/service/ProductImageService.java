package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.dto.response.ProductImageResponse;
import com.apnidukan.apnidukan.entity.Product;
import com.apnidukan.apnidukan.entity.ProductImage;
import com.apnidukan.apnidukan.entity.Shop;
import com.apnidukan.apnidukan.entity.Shopkeeper;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.repository.ProductImageRepository;
import com.apnidukan.apnidukan.repository.ProductRepository;
import com.apnidukan.apnidukan.repository.ShopRepository;
import com.apnidukan.apnidukan.repository.ShopkeeperRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

@Service
public class ProductImageService {
    private static final Logger LOGGER = LoggerFactory.getLogger(ProductImageService.class);
    private static final int MAX_IMAGES_PER_PRODUCT = 10;

    private final ProductImageRepository imageRepository;
    private final ProductRepository productRepository;
    private final ShopRepository shopRepository;
    private final ShopkeeperRepository shopkeeperRepository;
    private final ImageStorageService imageStorageService;

    public ProductImageService(ProductImageRepository imageRepository, ProductRepository productRepository,
                               ShopRepository shopRepository, ShopkeeperRepository shopkeeperRepository,
                               ImageStorageService imageStorageService) {
        this.imageRepository = imageRepository;
        this.productRepository = productRepository;
        this.shopRepository = shopRepository;
        this.shopkeeperRepository = shopkeeperRepository;
        this.imageStorageService = imageStorageService;
    }

    @Transactional
    public ProductImageResponse upload(Long userId, Long shopId, Long productId, MultipartFile file,
                                       int displayOrder, boolean primary) {
        Product product = ownedProduct(userId, shopId, productId);
        if (imageRepository.countByProduct_Id(productId) >= MAX_IMAGES_PER_PRODUCT) {
            throw new ApiException(HttpStatus.CONFLICT, "PRODUCT_IMAGE_LIMIT_REACHED",
                    "A product can have at most 10 images");
        }
        ImageStorageService.StoredImage stored = imageStorageService.store(
                "shops/" + shopId + "/products/" + productId, file);
        try {
            List<ProductImage> existing = imageRepository
                    .findAllByProduct_IdOrderByPrimaryDescDisplayOrderAscIdAsc(productId);
            boolean makePrimary = primary || existing.isEmpty();
            if (makePrimary) {
                existing.forEach(image -> image.setPrimary(false));
                imageRepository.saveAll(existing);
            }
            ProductImage image = new ProductImage();
            image.setProduct(product);
            image.setImageKey(stored.largeKey());
            image.setThumbnailKey(stored.thumbnailKey());
            image.setMediumKey(stored.mediumKey());
            image.setContentType(stored.contentType());
            image.setFileSize(stored.fileSize());
            image.setWidth(stored.width());
            image.setHeight(stored.height());
            image.setDisplayOrder(displayOrder);
            image.setPrimary(makePrimary);
            image = imageRepository.saveAndFlush(image);
            return response(image);
        } catch (RuntimeException failure) {
            cleanupAfterFailure(stored, failure);
            throw failure;
        }
    }

    @Transactional
    public void delete(Long userId, Long shopId, Long productId, Long imageId) {
        ownedProduct(userId, shopId, productId);
        ProductImage image = imageRepository.findById(imageId)
                .filter(candidate -> candidate.getProduct().getId().equals(productId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PRODUCT_IMAGE_NOT_FOUND",
                        "Product image not found"));
        String prefix = "shops/" + shopId + "/products/" + productId + "/";
        validateKey(image.getImageKey(), prefix);
        validateKey(image.getThumbnailKey(), prefix);
        validateKey(image.getMediumKey(), prefix);
        boolean wasPrimary = image.isPrimary();
        imageStorageService.delete(new ImageStorageService.StoredImage(image.getThumbnailKey(),
                image.getMediumKey(), image.getImageKey(), image.getContentType(),
                image.getFileSize() == null ? 0 : image.getFileSize(),
                image.getWidth() == null ? 0 : image.getWidth(),
                image.getHeight() == null ? 0 : image.getHeight()));
        imageRepository.delete(image);
        if (wasPrimary) {
            imageRepository.findAllByProduct_IdOrderByPrimaryDescDisplayOrderAscIdAsc(productId).stream()
                    .findFirst()
                    .ifPresent(replacement -> replacement.setPrimary(true));
        }
    }

    private Product ownedProduct(Long userId, Long shopId, Long productId) {
        Shopkeeper owner = shopkeeperRepository.findByUser_Id(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "SHOPKEEPER_PROFILE_REQUIRED",
                        "A shopkeeper profile is required"));
        Shop shop = shopRepository.findByIdAndShopkeeper_Id(shopId, owner.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SHOP_NOT_FOUND", "Shop not found"));
        return productRepository.findLockedByIdAndShopId(productId, shop.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND",
                        "Product not found"));
    }

    private ProductImageResponse response(ProductImage image) {
        return new ProductImageResponse(image.getId(), imageStorageService.url(image.getImageKey()),
                image.getDisplayOrder(), image.isPrimary(), imageStorageService.url(image.getThumbnailKey()),
                imageStorageService.url(image.getMediumKey()), image.getContentType(), image.getFileSize(),
                image.getWidth(), image.getHeight());
    }

    private void cleanupAfterFailure(ImageStorageService.StoredImage stored, RuntimeException failure) {
        try {
            imageStorageService.delete(stored);
        } catch (RuntimeException cleanupFailure) {
            LOGGER.error("Unable to clean up product image after failed metadata save", cleanupFailure);
            failure.addSuppressed(cleanupFailure);
        }
    }

    private void validateKey(String key, String prefix) {
        if (key != null && !key.isBlank() && (!key.startsWith(prefix) || key.contains(".."))) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STORED_IMAGE_KEY",
                    "Stored image metadata is invalid and cannot be modified");
        }
    }
}
