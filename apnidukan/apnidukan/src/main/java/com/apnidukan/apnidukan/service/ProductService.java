package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.dto.request.ProductRequest;
import com.apnidukan.apnidukan.dto.response.NearbyProductResponse;
import com.apnidukan.apnidukan.dto.response.ProductImageResponse;
import com.apnidukan.apnidukan.dto.response.ProductResponse;
import com.apnidukan.apnidukan.dto.response.PublicProductResponse;
import com.apnidukan.apnidukan.entity.Product;
import com.apnidukan.apnidukan.entity.ProductCategory;
import com.apnidukan.apnidukan.entity.ProductImage;
import com.apnidukan.apnidukan.entity.Shop;
import com.apnidukan.apnidukan.entity.Shopkeeper;
import com.apnidukan.apnidukan.enums.ProductStatus;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.repository.ProductCategoryRepository;
import com.apnidukan.apnidukan.repository.ProductImageRepository;
import com.apnidukan.apnidukan.repository.ProductRepository;
import com.apnidukan.apnidukan.repository.ShopRepository;
import com.apnidukan.apnidukan.repository.ShopkeeperRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ProductService {
    private static final double LATITUDE_KM_PER_DEGREE = 111.32;

    private final ProductRepository productRepository;
    private final ProductCategoryRepository categoryRepository;
    private final ProductImageRepository imageRepository;
    private final ShopRepository shopRepository;
    private final ShopkeeperRepository shopkeeperRepository;
    private final InventoryService inventoryService;
    private final ImageStorageService imageStorageService;

    @Autowired
    public ProductService(ProductRepository productRepository, ProductCategoryRepository categoryRepository,
                          ProductImageRepository imageRepository, ShopRepository shopRepository,
                          ShopkeeperRepository shopkeeperRepository, InventoryService inventoryService,
                          ImageStorageService imageStorageService) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.imageRepository = imageRepository;
        this.shopRepository = shopRepository;
        this.shopkeeperRepository = shopkeeperRepository;
        this.inventoryService = inventoryService;
        this.imageStorageService = imageStorageService;
    }

    public ProductService(ProductRepository productRepository, ProductCategoryRepository categoryRepository,
                          ProductImageRepository imageRepository, ShopRepository shopRepository,
                          ShopkeeperRepository shopkeeperRepository, InventoryService inventoryService) {
        this(productRepository, categoryRepository, imageRepository, shopRepository, shopkeeperRepository,
                inventoryService, null);
    }

    @Transactional
    public ProductResponse create(Long userId, Long shopId, ProductRequest request) {
        Shop shop = findOwnedShop(userId, shopId);
        if (!"APPROVED".equals(shop.getApprovalStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "SHOP_NOT_APPROVED",
                    "Products can only be published for approved shops");
        }
        ProductCategory category = activeCategory(request.categoryId());
        validateRequest(request);
        Product product = new Product();
        product.setShop(shop);
        apply(product, request, category);
        product.setStockQuantity(0);
        product.setMinimumStockLevel(0);
        product = productRepository.saveAndFlush(product);
        inventoryService.initializeProductStock(product, request.stockQuantity(), request.minimumStockLevel());
        return response(product, List.of());
    }

    @Transactional
    public ProductResponse update(Long userId, Long shopId, Long productId, ProductRequest request) {
        findOwnedShop(userId, shopId);
        Product product = productRepository.findByIdAndShop_Id(productId, shopId)
                .orElseThrow(this::productNotFound);
        ProductCategory category = activeCategory(request.categoryId());
        validateRequest(request);
        if (request.stockQuantity() != product.getStockQuantity()
                || request.minimumStockLevel() != product.getMinimumStockLevel()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "USE_INVENTORY_API",
                    "Update stock and minimum stock level through inventory management APIs");
        }
        if (ProductStatus.ACTIVE.name().equals(request.productStatus())
                && product.getStockQuantity() == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "PRODUCT_OUT_OF_STOCK",
                    "Restock the product before setting it active");
        }
        apply(product, request, category);
        return response(productRepository.saveAndFlush(product), imageResponses(productId));
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> listManagement(Long userId, Long shopId, Long categoryId, String status,
                                                String keyword, String sortBy, int page, int size) {
        Shop shop = findOwnedShop(userId, shopId);
        String normalizedStatus = normalizeStatus(status, true);
        Pageable pageable = pageRequest(page, size, sortBy, true);
        Page<Product> products = productRepository.findManagementProducts(shop.getId(), categoryId,
                normalizedStatus, normalizeKeyword(keyword), pageable);
        Map<Long, List<ProductImageResponse>> imagesByProduct = imagesFor(products.getContent());
        return products.map(product -> response(product,
                imagesByProduct.getOrDefault(product.getId(), List.of())));
    }

    @Transactional(readOnly = true)
    public ProductResponse getManagement(Long userId, Long shopId, Long productId) {
        findOwnedShop(userId, shopId);
        Product product = productRepository.findByIdAndShop_Id(productId, shopId)
                .orElseThrow(this::productNotFound);
        return response(product, imageResponses(productId));
    }

    @Transactional
    public ProductResponse changeAvailability(Long userId, Long shopId, Long productId, String status) {
        findOwnedShop(userId, shopId);
        Product product = productRepository.findByIdAndShop_Id(productId, shopId)
                .orElseThrow(this::productNotFound);
        String normalized = normalizeStatus(status, false);
        if (ProductStatus.ACTIVE.name().equals(normalized) && product.getStockQuantity() == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "PRODUCT_OUT_OF_STOCK",
                    "Restock the product before setting it active");
        }
        product.setProductStatus(normalized);
        return response(product, imageResponses(productId));
    }

    @Transactional
    public void deactivate(Long userId, Long shopId, Long productId) {
        findOwnedShop(userId, shopId);
        Product product = productRepository.findByIdAndShop_Id(productId, shopId)
                .orElseThrow(this::productNotFound);
        product.setProductStatus(ProductStatus.INACTIVE.name());
    }

    @Transactional(readOnly = true)
    public Page<PublicProductResponse> listPublicShopProducts(Long shopId, Long categoryId, String keyword,
                                                              String sortBy, int page, int size) {
        requirePublicShop(shopId);
        Page<Product> products = productRepository.findPublicShopProducts(shopId, categoryId,
                normalizeKeyword(keyword), pageRequest(page, size, sortBy, false));
        Map<Long, List<ProductImageResponse>> imagesByProduct = imagesFor(products.getContent());
        return products.map(product -> publicResponse(product,
                imagesByProduct.getOrDefault(product.getId(), List.of())));
    }

    @Transactional(readOnly = true)
    public PublicProductResponse getPublicShopProduct(Long shopId, Long productId) {
        requirePublicShop(shopId);
        Product product = productRepository.findPublicProduct(shopId, productId)
                .orElseThrow(this::productNotFound);
        return publicResponse(product, imageResponses(productId));
    }

    @Transactional(readOnly = true)
    public Page<NearbyProductResponse> findNearby(double latitude, double longitude, double radiusKm,
                                                  String keyword, Long categoryId, BigDecimal minPrice,
                                                  BigDecimal maxPrice, String sortBy, int page, int size) {
        validateCoordinates(latitude, longitude);
        if (!Double.isFinite(radiusKm) || radiusKm <= 0 || radiusKm > 500) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SEARCH_RADIUS",
                    "radiusKm must be greater than 0 and no greater than 500");
        }
        validatePriceRange(minPrice, maxPrice);
        String normalizedSort = normalizeNearbySort(sortBy);
        BoundingBox box = boundingBox(latitude, longitude, radiusKm);
        Page<ProductRepository.NearbyProductProjection> results = productRepository.findNearby(
                latitude, longitude, radiusKm, box.minLatitude(), box.maxLatitude(), box.minLongitude(),
                box.maxLongitude(), box.crossesDateline(), normalizeKeyword(keyword), categoryId,
                minPrice, maxPrice, normalizedSort, unsortedPageRequest(page, size));
        List<Long> productIds = results.getContent().stream()
                .map(ProductRepository.NearbyProductProjection::getProductId).toList();
        Map<Long, List<ProductImageResponse>> imagesByProduct = imagesForIds(productIds);
        return results.map(product -> new NearbyProductResponse(product.getProductId(), product.getProductName(),
                product.getDescription(), product.getBrand(), product.getCategory(), product.getMrp(),
                product.getSellingPrice(), product.getUnit(),
                imagesByProduct.getOrDefault(product.getProductId(), List.of()), product.getShopId(),
                product.getShopName(), product.getShopStatus(), product.getDistanceKm(),
                product.getDeliveryRadiusKm(), Boolean.TRUE.equals(product.getDeliverable())));
    }

    private Shop findOwnedShop(Long userId, Long shopId) {
        Shopkeeper owner = shopkeeperRepository.findByUser_Id(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "SHOPKEEPER_PROFILE_REQUIRED",
                        "A shopkeeper profile is required"));
        return shopRepository.findByIdAndShopkeeper_Id(shopId, owner.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SHOP_NOT_FOUND", "Shop not found"));
    }

    private Shop requirePublicShop(Long shopId) {
        return shopRepository.findPublicById(shopId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SHOP_NOT_FOUND", "Shop not found"));
    }

    private ProductCategory activeCategory(Long categoryId) {
        return categoryRepository.findByIdAndActiveTrue(categoryId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PRODUCT_CATEGORY",
                        "Selected product category does not exist or is inactive"));
    }

    private void validateRequest(ProductRequest request) {
        if (request.mrp().compareTo(request.sellingPrice()) < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PRODUCT_PRICE",
                    "sellingPrice must not be greater than mrp");
        }
    }

    private void validatePriceRange(BigDecimal minPrice, BigDecimal maxPrice) {
        if (minPrice != null && minPrice.signum() < 0
                || maxPrice != null && maxPrice.signum() < 0
                || minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PRICE_RANGE",
                    "Prices must be non-negative and minPrice must not exceed maxPrice");
        }
    }

    private void apply(Product product, ProductRequest request, ProductCategory category) {
        product.setCategory(category);
        product.setProductName(request.productName().trim());
        product.setDescription(trimToNull(request.description()));
        product.setBrand(trimToNull(request.brand()));
        product.setSku(request.sku().trim());
        product.setBarcode(trimToNull(request.barcode()));
        product.setMrp(request.mrp());
        product.setSellingPrice(request.sellingPrice());
        product.setUnit(request.unit().trim());
        product.setProductStatus(request.productStatus().trim());
    }

    private ProductResponse response(Product product, List<ProductImageResponse> images) {
        return new ProductResponse(product.getId(), product.getShop().getId(), product.getProductName(),
                product.getDescription(), product.getBrand(), product.getSku(), product.getBarcode(),
                product.getCategory().getId(), product.getCategory().getName(), product.getMrp(),
                product.getSellingPrice(), product.getUnit(), product.getProductStatus(),
                product.getStockQuantity(), product.getMinimumStockLevel(), images);
    }

    private PublicProductResponse publicResponse(Product product, List<ProductImageResponse> images) {
        return new PublicProductResponse(product.getId(), product.getProductName(), product.getDescription(),
                product.getBrand(), product.getCategory().getId(), product.getCategory().getName(),
                product.getMrp(), product.getSellingPrice(), product.getUnit(), images);
    }

    private List<ProductImageResponse> imageResponses(Long productId) {
        return imagesForIds(List.of(productId)).getOrDefault(productId, List.of());
    }

    private Map<Long, List<ProductImageResponse>> imagesFor(List<Product> products) {
        return imagesForIds(products.stream().map(Product::getId).toList());
    }

    private Map<Long, List<ProductImageResponse>> imagesForIds(List<Long> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        return imageRepository.findAllByProduct_IdInOrderByProduct_IdAscPrimaryDescDisplayOrderAscIdAsc(productIds)
                .stream().collect(Collectors.groupingBy(image -> image.getProduct().getId(),
                        Collectors.mapping(this::imageResponse, Collectors.toList())));
    }

    private ProductImageResponse imageResponse(ProductImage image) {
        String mainUrl = image.getImageUrl();
        String thumbnailUrl = null;
        String mediumUrl = null;
        if (imageStorageService != null) {
            mainUrl = imageStorageService.urlOrLegacy(image.getImageKey(), image.getImageUrl());
            thumbnailUrl = imageStorageService.url(image.getThumbnailKey());
            mediumUrl = imageStorageService.url(image.getMediumKey());
        }
        return new ProductImageResponse(image.getId(), mainUrl,
                image.getDisplayOrder(), image.isPrimary(), thumbnailUrl, mediumUrl,
                image.getContentType(), image.getFileSize(), image.getWidth(), image.getHeight());
    }

    private String normalizeStatus(String status, boolean allowAllStatuses) {
        if (status == null || status.isBlank()) {
            return null;
        }
        String normalized = status.trim().toUpperCase();
        Set<String> allowed = allowAllStatuses
                ? Set.of(ProductStatus.ACTIVE.name(), ProductStatus.INACTIVE.name(),
                ProductStatus.OUT_OF_STOCK.name(), ProductStatus.DISCONTINUED.name())
                : Set.of(ProductStatus.ACTIVE.name(), ProductStatus.INACTIVE.name());
        if (!allowed.contains(normalized)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PRODUCT_STATUS",
                    "Unsupported product status");
        }
        return normalized;
    }

    private String normalizeNearbySort(String sortBy) {
        String normalized = sortBy == null || sortBy.isBlank() ? "distance" : sortBy.trim().toLowerCase();
        if (!Set.of("distance", "name", "price").contains(normalized)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SORT",
                    "sortBy must be distance, name or price");
        }
        return normalized;
    }

    private Pageable pageRequest(int page, int size, String sortBy, boolean management) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PAGE",
                    "page must be non-negative and size must be between 1 and 100");
        }
        if (sortBy == null || sortBy.isBlank()) {
            return management ? PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))
                    : PageRequest.of(page, size, Sort.by("productName").ascending().and(Sort.by("id")));
        }
        String field = switch (sortBy.trim().toLowerCase()) {
            case "name" -> "productName";
            case "price" -> "sellingPrice";
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SORT",
                    "sortBy must be name or price");
        };
        return PageRequest.of(page, size, Sort.by(field).ascending().and(Sort.by("id")));
    }

    private String normalizeKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String normalized = keyword.trim();
        if (normalized.length() > 120) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_KEYWORD",
                    "keyword must be no longer than 120 characters");
        }
        return normalized;
    }

    private void validateCoordinates(double latitude, double longitude) {
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_COORDINATES",
                    "Latitude must be between -90 and 90 and longitude between -180 and 180");
        }
    }

    private BoundingBox boundingBox(double latitude, double longitude, double radiusKm) {
        double latitudeDelta = radiusKm / LATITUDE_KM_PER_DEGREE;
        double minLatitude = Math.max(-90.0, latitude - latitudeDelta);
        double maxLatitude = Math.min(90.0, latitude + latitudeDelta);
        double cosine = Math.cos(Math.toRadians(latitude));
        if (Math.abs(cosine) < 1e-8 || minLatitude <= -90.0 || maxLatitude >= 90.0) {
            return new BoundingBox(minLatitude, maxLatitude, -180.0, 180.0, true);
        }
        double longitudeDelta = Math.min(180.0, radiusKm / (LATITUDE_KM_PER_DEGREE * Math.abs(cosine)));
        double minLongitude = longitude - longitudeDelta;
        double maxLongitude = longitude + longitudeDelta;
        boolean crossesDateline = minLongitude < -180.0 || maxLongitude > 180.0;
        if (minLongitude < -180.0) {
            minLongitude += 360.0;
        } else if (maxLongitude > 180.0) {
            maxLongitude -= 360.0;
        }
        return new BoundingBox(minLatitude, maxLatitude, minLongitude, maxLongitude, crossesDateline);
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private Pageable unsortedPageRequest(int page, int size) {
        validatePage(page, size);
        return PageRequest.of(page, size);
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PAGE",
                    "page must be non-negative and size must be between 1 and 100");
        }
    }

    private ApiException productNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "Product not found");
    }

    private record BoundingBox(double minLatitude, double maxLatitude, double minLongitude,
                               double maxLongitude, boolean crossesDateline) {
    }
}
