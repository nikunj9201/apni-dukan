package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.dto.request.ShopkeeperProfileUpdateRequest;
import com.apnidukan.apnidukan.entity.Shopkeeper;
import com.apnidukan.apnidukan.entity.User;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.repository.ShopkeeperRepository;
import com.apnidukan.apnidukan.repository.UserRepository;
import com.apnidukan.apnidukan.service.ShopkeeperProfileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShopkeeperProfileServiceTests {
    private static final long USER_ID = 83L;
    @Mock private ShopkeeperRepository shopkeeperRepository;
    @Mock private UserRepository userRepository;

    private ShopkeeperProfileService service;
    private Shopkeeper shopkeeper;
    private User user;

    @BeforeEach
    void setUp() {
        service = new ShopkeeperProfileService(shopkeeperRepository, userRepository);
        user = CustomerProfileServiceTests.user(USER_ID, "shop@example.com", "SHOPKEEPER");
        shopkeeper = new Shopkeeper();
        shopkeeper.setId(31L);
        shopkeeper.setUser(user);
        shopkeeper.setBusinessName("Original Business");
        shopkeeper.setVerificationStatus("PENDING");
    }

    @Test
    void retrievesShopkeeperProfileWithoutSensitiveFieldsOrChangingApproval() {
        when(shopkeeperRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(shopkeeper));
        var response = service.getProfile(USER_ID);
        assertThat(response.id()).isEqualTo(31L);
        assertThat(response.verificationStatus()).isEqualTo("PENDING");
        assertThat(response.user().email()).isEqualTo("shop@example.com");
        assertThat(response.toString()).doesNotContain("passwordHash");
    }

    @Test
    void updatesOnlyPermittedBusinessAndUserProfileFields() {
        when(shopkeeperRepository.findLockedByUserId(USER_ID)).thenReturn(Optional.of(shopkeeper));
        when(userRepository.existsByMobileNumber("+919876543213")).thenReturn(false);
        var response = service.updateProfile(USER_ID,
                new ShopkeeperProfileUpdateRequest("Updated Business", "Updated Owner", "+919876543213"));
        assertThat(response.businessName()).isEqualTo("Updated Business");
        assertThat(response.verificationStatus()).isEqualTo("PENDING");
        assertThat(user.getFullName()).isEqualTo("Updated Owner");
        assertThat(user.isMobileVerified()).isFalse();
    }

    @Test
    void unknownShopkeeperProfileReturnsNotFound() {
        when(shopkeeperRepository.findByUser_Id(USER_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getProfile(USER_ID))
                .isInstanceOf(ApiException.class)
                .hasMessage("Shopkeeper profile not found");
    }
}
