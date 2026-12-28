package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.dto.request.OperatingHoursRequest;
import com.apnidukan.apnidukan.dto.request.ShopRegistrationRequest;
import com.apnidukan.apnidukan.entity.Shop;
import com.apnidukan.apnidukan.entity.ShopCategory;
import com.apnidukan.apnidukan.entity.Shopkeeper;
import com.apnidukan.apnidukan.enums.DayOfWeek;
import com.apnidukan.apnidukan.enums.ShopStatus;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.repository.AuditLogRepository;
import com.apnidukan.apnidukan.repository.ShopCategoryRepository;
import com.apnidukan.apnidukan.repository.ShopOperatingHoursRepository;
import com.apnidukan.apnidukan.repository.ShopRepository;
import com.apnidukan.apnidukan.repository.ShopkeeperRepository;
import com.apnidukan.apnidukan.service.ShopService;
import com.apnidukan.apnidukan.util.GeoDistance;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Page;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShopManagementTests {
    private static final long USER_ID = 83L;
    private static final long SHOP_ID = 12L;

    @Mock private ShopRepository shopRepository;
    @Mock private ShopkeeperRepository shopkeeperRepository;
    @Mock private ShopCategoryRepository categoryRepository;
    @Mock private ShopOperatingHoursRepository hoursRepository;
    @Mock private AuditLogRepository auditLogRepository;

    private ShopService service;
    private Shopkeeper owner;
    private ShopCategory category;

    @BeforeEach
    void setUp() {
        service = new ShopService(shopRepository, shopkeeperRepository, categoryRepository,
                hoursRepository, auditLogRepository, new ObjectMapper());
        owner = new Shopkeeper();
        owner.setId(5L);
        category = new ShopCategory();
        category.setId(9L);
        category.setName("Groceries");
        category.setActive(true);
    }

    @Test
    void registrationUsesAuthenticatedOwnerAndStartsPendingAndClosed() {
        when(shopkeeperRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(owner));
        when(categoryRepository.findByIdAndActiveTrue(9L)).thenReturn(Optional.of(category));
        when(shopRepository.saveAndFlush(any(Shop.class))).thenAnswer(invocation -> {
            Shop shop = invocation.getArgument(0);
            shop.setId(SHOP_ID);
            return shop;
        });
        when(hoursRepository.findAllByShop_IdOrderByDayOfWeekAsc(SHOP_ID)).thenReturn(List.of());

        var response = service.registerShop(USER_ID, registrationRequest());

        assertThat(response.shopId()).isEqualTo(SHOP_ID);
        assertThat(response.approvalStatus()).isEqualTo("PENDING");
        assertThat(response.shopStatus()).isEqualTo("CLOSED");
        verify(shopRepository).saveAndFlush(argThat(shop -> shop.getShopkeeper() == owner));
        verify(hoursRepository).saveAll(anyList());
    }

    @Test
    void unapprovedShopCannotBeOpened() {
        when(shopkeeperRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(owner));
        Shop shop = new Shop();
        shop.setShopkeeper(owner);
        shop.setApprovalStatus("PENDING");
        shop.setShopStatus(ShopStatus.CLOSED.name());
        when(shopRepository.findLockedByIdAndShopkeeperId(SHOP_ID, owner.getId()))
                .thenReturn(Optional.of(shop));

        assertThatThrownBy(() -> service.changeOwnerShopStatus(USER_ID, SHOP_ID, ShopStatus.OPEN))
                .isInstanceOf(ApiException.class)
                .hasMessage("Only approved shops can be opened or marked busy");
        verify(shopRepository, never()).save(any());
    }

    @Test
    void ownerCannotViewAnotherOwnersShop() {
        when(shopkeeperRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(owner));
        when(shopRepository.findByIdAndShopkeeper_Id(SHOP_ID, owner.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getOwnerShop(USER_ID, SHOP_ID))
                .isInstanceOf(ApiException.class)
                .hasMessage("Shop not found");
    }

    @Test
    void adminApprovalRecordsReviewerAndKeepsShopClosed() {
        Shop shop = adminReviewShop("PENDING");
        when(shopRepository.findByIdForUpdate(SHOP_ID)).thenReturn(Optional.of(shop));
        when(hoursRepository.findAllByShop_IdOrderByDayOfWeekAsc(SHOP_ID)).thenReturn(List.of());

        var response = service.approveShop(101L, SHOP_ID);

        assertThat(response.approvalStatus()).isEqualTo("APPROVED");
        assertThat(response.shopStatus()).isEqualTo("CLOSED");
        assertThat(shop.getReviewedBy().getId()).isEqualTo(101L);
        assertThat(shop.getReviewedAt()).isNotNull();
        verify(auditLogRepository).save(argThat(log -> "SHOP_APPROVED".equals(log.getAction())));
    }

    @Test
    void adminRejectionStoresReasonAndAuditEntry() {
        Shop shop = adminReviewShop("PENDING");
        when(shopRepository.findByIdForUpdate(SHOP_ID)).thenReturn(Optional.of(shop));
        when(hoursRepository.findAllByShop_IdOrderByDayOfWeekAsc(SHOP_ID)).thenReturn(List.of());

        var response = service.rejectShop(101L, SHOP_ID, "  Missing business documents  ");

        assertThat(response.approvalStatus()).isEqualTo("REJECTED");
        assertThat(response.rejectionReason()).isEqualTo("Missing business documents");
        verify(auditLogRepository).save(argThat(log -> "SHOP_REJECTED".equals(log.getAction())
                && log.getNewValues().contains("Missing business documents")));
    }

    @Test
    void suspensionClosesShopAndReactivationRequiresFreshOwnerOpening() {
        Shop shop = adminReviewShop("APPROVED");
        shop.setShopStatus(ShopStatus.OPEN.name());
        when(shopRepository.findByIdForUpdate(SHOP_ID)).thenReturn(Optional.of(shop));
        when(hoursRepository.findAllByShop_IdOrderByDayOfWeekAsc(SHOP_ID)).thenReturn(List.of());

        var suspended = service.suspendShop(101L, SHOP_ID);

        assertThat(suspended.approvalStatus()).isEqualTo("SUSPENDED");
        assertThat(suspended.shopStatus()).isEqualTo("CLOSED");
        assertThat(shop.getReviewedBy().getId()).isEqualTo(101L);
        assertThat(service.reactivateShop(101L, SHOP_ID).approvalStatus()).isEqualTo("APPROVED");
        assertThat(shop.getShopStatus()).isEqualTo("CLOSED");
        verify(auditLogRepository, times(2)).save(any());
    }

    @Test
    void nearbySearchPassesRequestedRadiusCategoryStatusAndPageToDatabase() {
        when(shopRepository.findNearby(anyDouble(), anyDouble(), anyDouble(), anyDouble(), anyDouble(),
                anyDouble(), anyDouble(), anyBoolean(), any(), any(), anyString(), any()))
                .thenReturn(Page.empty());

        var results = service.findNearby(18.5, 73.8, 1.0, 9L, ShopStatus.OPEN,
                "distance", 2, 15);

        assertThat(results.getContent()).isEmpty();
        verify(shopRepository).findNearby(eq(18.5), eq(73.8), eq(1.0),
                anyDouble(), anyDouble(), anyDouble(), anyDouble(), anyBoolean(),
                eq(9L), eq("OPEN"), eq("distance"),
                argThat(pageable -> pageable.getPageNumber() == 2 && pageable.getPageSize() == 15));
    }

    @Test
    void rejectsOperatingHoursMissingAWeekday() {
        ShopRegistrationRequest request = registrationRequest();
        ShopRegistrationRequest invalid = new ShopRegistrationRequest(request.shopName(), request.description(),
                request.contactNumber(), request.email(), request.shopCategoryId(), request.address(),
                request.area(), request.landmark(), request.city(), request.state(), request.pincode(),
                request.latitude(), request.longitude(), request.deliveryRadiusKm(), request.minimumOrderAmount(),
                request.estimatedDeliveryMinutes(), request.openingTime(), request.closingTime(),
                request.operatingHours().subList(0, 6));
        when(shopkeeperRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(owner));
        when(categoryRepository.findByIdAndActiveTrue(9L)).thenReturn(Optional.of(category));

        assertThatThrownBy(() -> service.registerShop(USER_ID, invalid))
                .isInstanceOf(ApiException.class)
                .hasMessage("Provide exactly one operating-hours entry for each day of the week");
        verify(shopRepository, never()).saveAndFlush(any());
    }

    @Test
    void haversineDistanceIsAccurateForKnownOneDegreeEquatorialDistance() {
        assertThat(GeoDistance.haversineKm(0, 0, 0, 1)).isBetween(111.1, 111.3);
    }

    private ShopRegistrationRequest registrationRequest() {
        List<OperatingHoursRequest> hours = Arrays.stream(DayOfWeek.values())
                .map(day -> new OperatingHoursRequest(day, true,
                        LocalTime.of(9, 0), LocalTime.of(18, 0))).toList();
        return new ShopRegistrationRequest("Local Store", "Neighborhood store", "9876543210",
                "store@example.com", 9L, "1 Main Road", "Central", "Near the park",
                "Pune", "Maharashtra", "411001", new BigDecimal("18.5204000"),
                new BigDecimal("73.8567000"), new BigDecimal("2.00"), new BigDecimal("100.00"),
                30, LocalTime.of(9, 0), LocalTime.of(18, 0), hours);
    }

    private Shop adminReviewShop(String approvalStatus) {
        Shop shop = new Shop();
        shop.setId(SHOP_ID);
        shop.setCategory(category);
        shop.setShopName("Local Store");
        shop.setApprovalStatus(approvalStatus);
        shop.setShopStatus(ShopStatus.CLOSED.name());
        shop.setDeliveryRadiusKm(new BigDecimal("2.00"));
        shop.setMinimumOrderAmount(new BigDecimal("100.00"));
        shop.setOpeningTime(LocalTime.of(9, 0));
        shop.setClosingTime(LocalTime.of(18, 0));
        return shop;
    }
}
