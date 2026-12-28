package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.dto.response.ShopImageResponse;
import com.apnidukan.apnidukan.entity.Shop;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.repository.ShopRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
public class ShopImageService {
    private static final Logger LOGGER = LoggerFactory.getLogger(ShopImageService.class);

    private final ShopRepository shopRepository;
    private final ImageStorageService imageStorageService;

    public ShopImageService(ShopRepository shopRepository, ImageStorageService imageStorageService) {
        this.shopRepository = shopRepository;
        this.imageStorageService = imageStorageService;
    }

    @Transactional
    public ShopImageResponse upload(Long userId, Long shopId, String imageType, MultipartFile file) {
        Shop shop = ownedShop(userId, shopId);
        String normalizedType = normalizeType(imageType);
        List<String> oldKeys = currentKeys(shop, normalizedType);
        ImageStorageService.StoredImage stored = imageStorageService.store(
                "shops/" + shopId + "/" + normalizedType, file);
        setImage(shop, normalizedType, stored);
        ShopImageResponse response;
        try {
            response = response(normalizedType, stored);
            shopRepository.saveAndFlush(shop);
        } catch (RuntimeException failure) {
            try {
                imageStorageService.delete(stored);
            } catch (RuntimeException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
            throw failure;
        }
        try {
            imageStorageService.deleteKeys(oldKeys);
        } catch (RuntimeException cleanupFailure) {
            LOGGER.error("Unable to clean up replaced R2 image for shop {} image type {}",
                    shopId, normalizedType, cleanupFailure);
        }
        return response;
    }

    @Transactional
    public void delete(Long userId, Long shopId, String imageType) {
        Shop shop = ownedShop(userId, shopId);
        String normalizedType = normalizeType(imageType);
        List<String> keys = currentKeys(shop, normalizedType);
        if (keys.stream().allMatch(key -> key == null || key.isBlank())) {
            return;
        }
        imageStorageService.deleteKeys(keys);
        clearImage(shop, normalizedType);
        shopRepository.saveAndFlush(shop);
    }

    private Shop ownedShop(Long userId, Long shopId) {
        return shopRepository.findLockedByIdAndShopkeeperUserId(shopId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SHOP_NOT_FOUND", "Shop not found"));
    }

    private String normalizeType(String imageType) {
        if ("logo".equalsIgnoreCase(imageType)) {
            return "logo";
        }
        if ("cover".equalsIgnoreCase(imageType)) {
            return "cover";
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SHOP_IMAGE_TYPE",
                "Image type must be logo or cover");
    }

    private List<String> currentKeys(Shop shop, String imageType) {
        String prefix = "shops/" + shop.getId() + "/" + imageType + "/";
        if ("logo".equals(imageType)) {
            return List.of(safeKey(shop.getLogoImageKey(), prefix), safeKey(shop.getLogoThumbnailKey(), prefix),
                    safeKey(shop.getLogoMediumKey(), prefix));
        }
        return List.of(safeKey(shop.getCoverImageKey(), prefix), safeKey(shop.getCoverThumbnailKey(), prefix),
                safeKey(shop.getCoverMediumKey(), prefix));
    }

    private String safeKey(String value, String prefix) {
        if (value == null) {
            return "";
        }
        if (!value.isBlank() && (!value.startsWith(prefix) || value.contains(".."))) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STORED_IMAGE_KEY",
                    "Stored image metadata is invalid and cannot be modified");
        }
        return value;
    }

    private void setImage(Shop shop, String imageType, ImageStorageService.StoredImage image) {
        if ("logo".equals(imageType)) {
            shop.setLogoImageKey(image.largeKey());
            shop.setLogoThumbnailKey(image.thumbnailKey());
            shop.setLogoMediumKey(image.mediumKey());
            shop.setLogoContentType(image.contentType());
            shop.setLogoFileSize(image.fileSize());
            shop.setLogoWidth(image.width());
            shop.setLogoHeight(image.height());
            return;
        }
        shop.setCoverImageKey(image.largeKey());
        shop.setCoverThumbnailKey(image.thumbnailKey());
        shop.setCoverMediumKey(image.mediumKey());
        shop.setCoverContentType(image.contentType());
        shop.setCoverFileSize(image.fileSize());
        shop.setCoverWidth(image.width());
        shop.setCoverHeight(image.height());
    }

    private void clearImage(Shop shop, String imageType) {
        if ("logo".equals(imageType)) {
            shop.setLogoImageKey(null);
            shop.setLogoThumbnailKey(null);
            shop.setLogoMediumKey(null);
            shop.setLogoContentType(null);
            shop.setLogoFileSize(null);
            shop.setLogoWidth(null);
            shop.setLogoHeight(null);
            return;
        }
        shop.setCoverImageKey(null);
        shop.setCoverThumbnailKey(null);
        shop.setCoverMediumKey(null);
        shop.setCoverContentType(null);
        shop.setCoverFileSize(null);
        shop.setCoverWidth(null);
        shop.setCoverHeight(null);
    }

    private ShopImageResponse response(String imageType, ImageStorageService.StoredImage image) {
        return new ShopImageResponse(imageType, imageStorageService.url(image.largeKey()),
                imageStorageService.url(image.thumbnailKey()), image.contentType(), image.fileSize(),
                image.width(), image.height());
    }
}
