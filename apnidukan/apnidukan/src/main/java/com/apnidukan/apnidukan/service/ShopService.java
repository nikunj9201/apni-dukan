package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.dto.request.OperatingHoursRequest;
import com.apnidukan.apnidukan.dto.request.ShopRegistrationRequest;
import com.apnidukan.apnidukan.dto.request.ShopUpdateRequest;
import com.apnidukan.apnidukan.dto.response.NearbyShopResponse;
import com.apnidukan.apnidukan.dto.response.OperatingHoursResponse;
import com.apnidukan.apnidukan.dto.response.ShopResponse;
import com.apnidukan.apnidukan.entity.AuditLog;
import com.apnidukan.apnidukan.entity.Shop;
import com.apnidukan.apnidukan.entity.ShopCategory;
import com.apnidukan.apnidukan.entity.Shopkeeper;
import com.apnidukan.apnidukan.entity.ShopOperatingHours;
import com.apnidukan.apnidukan.entity.User;
import com.apnidukan.apnidukan.enums.DayOfWeek;
import com.apnidukan.apnidukan.enums.ShopApprovalStatus;
import com.apnidukan.apnidukan.enums.ShopStatus;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.repository.AuditLogRepository;
import com.apnidukan.apnidukan.repository.ShopCategoryRepository;
import com.apnidukan.apnidukan.repository.ShopOperatingHoursRepository;
import com.apnidukan.apnidukan.repository.ShopRepository;
import com.apnidukan.apnidukan.repository.ShopkeeperRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ShopService {
    private static final double LATITUDE_KM_PER_DEGREE = 111.32;

    private final ShopRepository shopRepository;
    private final ShopkeeperRepository shopkeeperRepository;
    private final ShopCategoryRepository categoryRepository;
    private final ShopOperatingHoursRepository hoursRepository;
    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;
    private final ImageStorageService imageStorageService;

    @Autowired
    public ShopService(ShopRepository shopRepository, ShopkeeperRepository shopkeeperRepository,
                      ShopCategoryRepository categoryRepository,
                      ShopOperatingHoursRepository hoursRepository,
                      AuditLogRepository auditLogRepository, ObjectMapper objectMapper,
                      ImageStorageService imageStorageService) {
        this.shopRepository = shopRepository;
        this.shopkeeperRepository = shopkeeperRepository;
        this.categoryRepository = categoryRepository;
        this.hoursRepository = hoursRepository;
        this.auditLogRepository = auditLogRepository;
        this.objectMapper = objectMapper;
        this.imageStorageService = imageStorageService;
    }

    public ShopService(ShopRepository shopRepository, ShopkeeperRepository shopkeeperRepository,
                      ShopCategoryRepository categoryRepository,
                      ShopOperatingHoursRepository hoursRepository,
                      AuditLogRepository auditLogRepository, ObjectMapper objectMapper) {
        this(shopRepository, shopkeeperRepository, categoryRepository, hoursRepository,
                auditLogRepository, objectMapper, null);
    }

    @Transactional
    public ShopResponse registerShop(Long authenticatedUserId, ShopRegistrationRequest request) {
        Shopkeeper owner = shopkeeperRepository.findByUser_Id(authenticatedUserId)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "SHOPKEEPER_PROFILE_REQUIRED",
                        "A shopkeeper profile is required to register a shop"));
        ShopCategory category = categoryRepository.findByIdAndActiveTrue(request.shopCategoryId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SHOP_CATEGORY",
                        "Selected shop category does not exist or is inactive"));
        validateHours(request.operatingHours());
        Shop shop = new Shop();
        shop.setShopkeeper(owner);
        applyShopData(shop, request, category);
        shop.setShopStatus(ShopStatus.CLOSED.name());
        shop.setApprovalStatus(ShopApprovalStatus.PENDING.name());
        shop.setRejectionReason(null);
        shop.setReviewedAt(null);
        shop.setReviewedBy(null);
        shop = shopRepository.saveAndFlush(shop);
        replaceOperatingHours(shop, request.operatingHours());
        return toResponse(shop, true, true);
    }

    @Transactional(readOnly = true)
    public ShopResponse getPublicShop(Long shopId) {
        Shop shop = shopRepository.findPublicById(shopId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SHOP_NOT_FOUND",
                        "Shop not found"));
        return toResponse(shop, false, false);
    }

    @Transactional(readOnly = true)
    public Page<ShopResponse> getOwnerShops(Long authenticatedUserId, int page, int size) {
        Shopkeeper owner = findShopkeeper(authenticatedUserId);
        Page<Shop> shops = shopRepository.findAllByShopkeeper_IdOrderByCreatedAtDesc(
                owner.getId(), pageRequest(page, size));
        return mapShopPage(shops, true, true);
    }

    @Transactional(readOnly = true)
    public ShopResponse getOwnerShop(Long authenticatedUserId, Long shopId) {
        Shopkeeper owner = findShopkeeper(authenticatedUserId);
        Shop shop = shopRepository.findByIdAndShopkeeper_Id(shopId, owner.getId())
                .orElseThrow(this::shopNotFound);
        return toResponse(shop, true, true);
    }

    @Transactional
    public ShopResponse updateOwnerShop(Long authenticatedUserId, Long shopId, ShopUpdateRequest request) {
        Shopkeeper owner = findShopkeeper(authenticatedUserId);
        Shop shop = shopRepository.findLockedByIdAndShopkeeperId(shopId, owner.getId())
                .orElseThrow(this::shopNotFound);
        ShopCategory category = categoryRepository.findByIdAndActiveTrue(request.shopCategoryId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SHOP_CATEGORY",
                        "Selected shop category does not exist or is inactive"));
        validateHours(request.operatingHours());
        String oldApproval = shop.getApprovalStatus();
        applyShopData(shop, request, category);
        if (ShopApprovalStatus.APPROVED.name().equals(oldApproval)
                || ShopApprovalStatus.REJECTED.name().equals(oldApproval)) {
            shop.setApprovalStatus(ShopApprovalStatus.PENDING.name());
            shop.setShopStatus(ShopStatus.CLOSED.name());
            shop.setRejectionReason(null);
            shop.setReviewedAt(null);
            shop.setReviewedBy(null);
        }
        replaceOperatingHours(shop, request.operatingHours());
        return toResponse(shop, true, true);
    }

    @Transactional
    public ShopResponse changeOwnerShopStatus(Long authenticatedUserId, Long shopId, ShopStatus status) {
        Shopkeeper owner = findShopkeeper(authenticatedUserId);
        Shop shop = shopRepository.findLockedByIdAndShopkeeperId(shopId, owner.getId())
                .orElseThrow(this::shopNotFound);
        if (status != ShopStatus.CLOSED
                && !ShopApprovalStatus.APPROVED.name().equals(shop.getApprovalStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "SHOP_NOT_APPROVED",
                    "Only approved shops can be opened or marked busy");
        }
        shop.setShopStatus(status.name());
        return toResponse(shop, true, true);
    }

    @Transactional(readOnly = true)
    public Page<NearbyShopResponse> findNearby(double latitude, double longitude, double radiusKm,
                                               Long categoryId, ShopStatus status, String sortBy,
                                               int page, int size) {
        validateCoordinates(latitude, longitude);
        if (!Double.isFinite(radiusKm) || radiusKm <= 0 || radiusKm > 500) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SEARCH_RADIUS",
                    "radiusKm must be greater than 0 and no greater than 500");
        }
        String normalizedSort = sortBy == null || sortBy.isBlank() ? "distance" : sortBy.toLowerCase();
        if (!Set.of("distance", "nearest", "name").contains(normalizedSort)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SORT",
                    "sortBy must be distance, nearest or name");
        }
        BoundingBox box = boundingBox(latitude, longitude, radiusKm);
        Page<ShopRepository.NearbyShopProjection> result = shopRepository.findNearby(
                latitude, longitude, radiusKm,
                box.minLatitude(), box.maxLatitude(), box.minLongitude(), box.maxLongitude(),
                box.crossesDateline(), categoryId, status == null ? null : status.name(),
                normalizedSort.equals("name") ? "name" : "distance", pageRequest(page, size));
        return result.map(shop -> new NearbyShopResponse(shop.getShopId(), shop.getShopName(),
                shop.getDescription(), shop.getShopCategory(), shop.getAddress(), shop.getArea(), shop.getCity(),
                shop.getLatitude(), shop.getLongitude(), shop.getShopStatus(), shop.getDistanceKm(),
                shop.getDeliveryRadiusKm(), Boolean.TRUE.equals(shop.getDeliverable()),
                shop.getMinimumOrderAmount(), shop.getEstimatedDeliveryMinutes(),
                shop.getOpeningTime(), shop.getClosingTime()));
    }

    @Transactional(readOnly = true)
    public Page<ShopResponse> getAllAdminShops(int page, int size) {
        return mapShopPage(shopRepository.findAllByOrderByCreatedAtDesc(pageRequest(page, size)), true, true);
    }

    @Transactional(readOnly = true)
    public Page<ShopResponse> getPendingAdminShops(int page, int size) {
        return mapShopPage(shopRepository.findAllByApprovalStatusOrderByCreatedAtDesc(
                ShopApprovalStatus.PENDING.name(), pageRequest(page, size)), true, true);
    }

    @Transactional(readOnly = true)
    public ShopResponse getAdminShop(Long shopId) {
        return toResponse(shopRepository.findDetailedById(shopId).orElseThrow(this::shopNotFound), true, true);
    }

    @Transactional
    public ShopResponse approveShop(Long adminUserId, Long shopId) {
        Shop shop = findLockedShop(shopId);
        if (!ShopApprovalStatus.PENDING.name().equals(shop.getApprovalStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_SHOP_TRANSITION",
                    "Only pending shops can be approved");
        }
        String previous = shop.getApprovalStatus();
        shop.setApprovalStatus(ShopApprovalStatus.APPROVED.name());
        shop.setShopStatus(ShopStatus.CLOSED.name());
        shop.setRejectionReason(null);
        markReviewed(shop, adminUserId);
        recordAudit(adminUserId, "SHOP_APPROVED", shop, Map.of("approvalStatus", previous),
                Map.of("approvalStatus", shop.getApprovalStatus()));
        return toResponse(shop, true, true);
    }

    @Transactional
    public ShopResponse rejectShop(Long adminUserId, Long shopId, String reason) {
        Shop shop = findLockedShop(shopId);
        if (!ShopApprovalStatus.PENDING.name().equals(shop.getApprovalStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_SHOP_TRANSITION",
                    "Only pending shops can be rejected");
        }
        String previous = shop.getApprovalStatus();
        shop.setApprovalStatus(ShopApprovalStatus.REJECTED.name());
        shop.setShopStatus(ShopStatus.CLOSED.name());
        shop.setRejectionReason(reason.trim());
        markReviewed(shop, adminUserId);
        recordAudit(adminUserId, "SHOP_REJECTED", shop, Map.of("approvalStatus", previous),
                Map.of("approvalStatus", shop.getApprovalStatus(), "reason", reason.trim()));
        return toResponse(shop, true, true);
    }

    @Transactional
    public ShopResponse suspendShop(Long adminUserId, Long shopId) {
        Shop shop = findLockedShop(shopId);
        if (!ShopApprovalStatus.APPROVED.name().equals(shop.getApprovalStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_SHOP_TRANSITION",
                    "Only approved shops can be suspended");
        }
        String previous = shop.getApprovalStatus();
        shop.setApprovalStatus(ShopApprovalStatus.SUSPENDED.name());
        shop.setShopStatus(ShopStatus.CLOSED.name());
        markReviewed(shop, adminUserId);
        recordAudit(adminUserId, "SHOP_SUSPENDED", shop, Map.of("approvalStatus", previous),
                Map.of("approvalStatus", shop.getApprovalStatus()));
        return toResponse(shop, true, true);
    }

    @Transactional
    public ShopResponse reactivateShop(Long adminUserId, Long shopId) {
        Shop shop = findLockedShop(shopId);
        if (!ShopApprovalStatus.SUSPENDED.name().equals(shop.getApprovalStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_SHOP_TRANSITION",
                    "Only suspended shops can be reactivated");
        }
        shop.setApprovalStatus(ShopApprovalStatus.APPROVED.name());
        shop.setShopStatus(ShopStatus.CLOSED.name());
        markReviewed(shop, adminUserId);
        recordAudit(adminUserId, "SHOP_REACTIVATED", shop,
                Map.of("approvalStatus", ShopApprovalStatus.SUSPENDED.name()),
                Map.of("approvalStatus", shop.getApprovalStatus()));
        return toResponse(shop, true, true);
    }

    private Shopkeeper findShopkeeper(Long userId) {
        return shopkeeperRepository.findByUser_Id(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "SHOPKEEPER_PROFILE_REQUIRED",
                        "A shopkeeper profile is required"));
    }

    private Shop findLockedShop(Long shopId) {
        return shopRepository.findByIdForUpdate(shopId).orElseThrow(this::shopNotFound);
    }

    private void applyShopData(Shop shop, ShopRegistrationRequest request, ShopCategory category) {
        shop.setCategory(category);
        shop.setShopName(request.shopName().trim());
        shop.setDescription(trimToNull(request.description()));
        shop.setContactNumber(request.contactNumber().trim());
        shop.setEmail(trimToNull(request.email()));
        shop.setAddress(request.address().trim());
        shop.setArea(request.area().trim());
        shop.setLandmark(trimToNull(request.landmark()));
        shop.setCity(request.city().trim());
        shop.setState(request.state().trim());
        shop.setPincode(request.pincode().trim());
        shop.setLatitude(request.latitude());
        shop.setLongitude(request.longitude());
        shop.setDeliveryRadiusKm(request.deliveryRadiusKm());
        shop.setMinimumOrderAmount(request.minimumOrderAmount());
        shop.setEstimatedDeliveryMinutes(request.estimatedDeliveryMinutes());
        shop.setOpeningTime(request.openingTime());
        shop.setClosingTime(request.closingTime());
    }

    private void applyShopData(Shop shop, ShopUpdateRequest request, ShopCategory category) {
        shop.setCategory(category);
        shop.setShopName(request.shopName().trim());
        shop.setDescription(trimToNull(request.description()));
        shop.setContactNumber(request.contactNumber().trim());
        shop.setEmail(trimToNull(request.email()));
        shop.setAddress(request.address().trim());
        shop.setArea(request.area().trim());
        shop.setLandmark(trimToNull(request.landmark()));
        shop.setCity(request.city().trim());
        shop.setState(request.state().trim());
        shop.setPincode(request.pincode().trim());
        shop.setLatitude(request.latitude());
        shop.setLongitude(request.longitude());
        shop.setDeliveryRadiusKm(request.deliveryRadiusKm());
        shop.setMinimumOrderAmount(request.minimumOrderAmount());
        shop.setEstimatedDeliveryMinutes(request.estimatedDeliveryMinutes());
        shop.setOpeningTime(request.openingTime());
        shop.setClosingTime(request.closingTime());
    }

    private void validateHours(List<OperatingHoursRequest> hours) {
        if (hours == null || hours.size() != DayOfWeek.values().length
                || hours.stream().map(OperatingHoursRequest::day).distinct().count() != DayOfWeek.values().length
                || !hours.stream().map(OperatingHoursRequest::day).collect(
                java.util.stream.Collectors.toSet()).containsAll(EnumSet.allOf(DayOfWeek.class))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_OPERATING_HOURS",
                    "Provide exactly one operating-hours entry for each day of the week");
        }
        for (OperatingHoursRequest day : hours) {
            if (day.isOpen() && (day.openingTime() == null || day.closingTime() == null
                    || !day.openingTime().isBefore(day.closingTime()))) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_OPERATING_HOURS",
                        "Open-day hours must be a same-day time range; overnight schedules are not supported");
            }
            if (!day.isOpen() && (day.openingTime() != null || day.closingTime() != null)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_OPERATING_HOURS",
                        "Closed days cannot include opening or closing times");
            }
        }
    }

    private void replaceOperatingHours(Shop shop, List<OperatingHoursRequest> requestedHours) {
        hoursRepository.deleteAllByShop_Id(shop.getId());
        List<ShopOperatingHours> hours = new ArrayList<>();
        for (OperatingHoursRequest request : requestedHours) {
            ShopOperatingHours operatingHours = new ShopOperatingHours();
            operatingHours.setShop(shop);
            operatingHours.setDayOfWeek(request.day().databaseValue());
            operatingHours.setClosed(!request.isOpen());
            operatingHours.setOpeningTime(request.openingTime());
            operatingHours.setClosingTime(request.closingTime());
            hours.add(operatingHours);
        }
        hoursRepository.saveAll(hours);
    }

    private ShopResponse toResponse(Shop shop, boolean includeApproval, boolean includeReason) {
        List<OperatingHoursResponse> hours = hoursRepository.findAllByShop_IdOrderByDayOfWeekAsc(shop.getId())
                .stream().map(item -> new OperatingHoursResponse(
                        DayOfWeek.values()[item.getDayOfWeek() - 1], !item.isClosed(),
                        item.getOpeningTime(), item.getClosingTime())).toList();
        return toResponse(shop, hours, includeApproval, includeReason);
    }

    private ShopResponse toResponse(Shop shop, List<OperatingHoursResponse> hours,
                                    boolean includeApproval, boolean includeReason) {
        return new ShopResponse(shop.getId(), shop.getShopName(), shop.getDescription(), shop.getContactNumber(),
                shop.getEmail(), shop.getCategory().getId(), shop.getCategory().getName(), shop.getAddress(),
                shop.getArea(), shop.getLandmark(), shop.getCity(), shop.getState(), shop.getPincode(),
                shop.getLatitude(), shop.getLongitude(), shop.getShopStatus(),
                includeApproval ? shop.getApprovalStatus() : null,
                includeReason ? shop.getRejectionReason() : null, shop.getDeliveryRadiusKm(),
                shop.getMinimumOrderAmount(), shop.getEstimatedDeliveryMinutes(), shop.getOpeningTime(),
                shop.getClosingTime(), hours, imageUrl(shop.getLogoImageKey()),
                imageUrl(shop.getLogoThumbnailKey()), imageUrl(shop.getCoverImageKey()),
                imageUrl(shop.getCoverThumbnailKey()));
    }

    private String imageUrl(String key) {
        return imageStorageService == null ? null : imageStorageService.url(key);
    }

    private Page<ShopResponse> mapShopPage(Page<Shop> page, boolean includeApproval, boolean includeReason) {
        List<Long> ids = page.getContent().stream().map(Shop::getId).toList();
        Map<Long, List<OperatingHoursResponse>> hoursByShop = ids.isEmpty() ? Map.of()
                : hoursRepository.findAllByShop_IdInOrderByDayOfWeekAsc(ids).stream()
                .collect(java.util.stream.Collectors.groupingBy(item -> item.getShop().getId(),
                        java.util.stream.Collectors.mapping(item -> new OperatingHoursResponse(
                                DayOfWeek.values()[item.getDayOfWeek() - 1], !item.isClosed(),
                                item.getOpeningTime(), item.getClosingTime()),
                                java.util.stream.Collectors.toList())));
        return page.map(shop -> toResponse(shop, hoursByShop.getOrDefault(shop.getId(), List.of()),
                includeApproval, includeReason));
    }

    private void markReviewed(Shop shop, Long adminUserId) {
        User admin = new User();
        admin.setId(adminUserId);
        shop.setReviewedBy(admin);
        shop.setReviewedAt(LocalDateTime.now(ZoneOffset.UTC));
    }

    private void recordAudit(Long adminUserId, String action, Shop shop,
                             Map<String, Object> oldValues, Map<String, Object> newValues) {
        AuditLog log = new AuditLog();
        User actor = new User();
        actor.setId(adminUserId);
        log.setActor(actor);
        log.setAction(action);
        log.setEntityType("SHOP");
        log.setEntityId(shop.getId());
        log.setOldValues(writeJson(oldValues));
        log.setNewValues(writeJson(newValues));
        auditLogRepository.save(log);
    }

    private String writeJson(Map<String, Object> values) {
        try {
            return objectMapper.writeValueAsString(values);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize shop audit data", exception);
        }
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
        return new BoundingBox(minLatitude, maxLatitude,
                Math.max(-180.0, minLongitude), Math.min(180.0, maxLongitude), crossesDateline);
    }

    private Pageable pageRequest(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PAGE",
                    "page must be non-negative and size must be between 1 and 100");
        }
        return PageRequest.of(page, size);
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private ApiException shopNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "SHOP_NOT_FOUND", "Shop not found");
    }

    private record BoundingBox(double minLatitude, double maxLatitude, double minLongitude,
                               double maxLongitude, boolean crossesDateline) {
    }

}
