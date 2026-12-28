package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.dto.request.ShopkeeperProfileUpdateRequest;
import com.apnidukan.apnidukan.dto.response.ShopkeeperProfileResponse;
import com.apnidukan.apnidukan.dto.response.UserResponse;
import com.apnidukan.apnidukan.entity.Shopkeeper;
import com.apnidukan.apnidukan.entity.User;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.repository.ShopkeeperRepository;
import com.apnidukan.apnidukan.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ShopkeeperProfileService {
    private final ShopkeeperRepository shopkeeperRepository;
    private final UserRepository userRepository;

    public ShopkeeperProfileService(ShopkeeperRepository shopkeeperRepository, UserRepository userRepository) {
        this.shopkeeperRepository = shopkeeperRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public ShopkeeperProfileResponse getProfile(Long authenticatedUserId) {
        return toResponse(findProfile(authenticatedUserId));
    }

    @Transactional
    public ShopkeeperProfileResponse updateProfile(Long authenticatedUserId,
                                                    ShopkeeperProfileUpdateRequest request) {
        Shopkeeper shopkeeper = shopkeeperRepository.findLockedByUserId(authenticatedUserId)
                .orElseThrow(this::profileNotFound);
        User user = shopkeeper.getUser();
        if (request.businessName() != null) {
            shopkeeper.setBusinessName(request.businessName().isBlank() ? null : request.businessName().trim());
        }
        if (request.fullName() != null) {
            if (request.fullName().isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PROFILE", "Full name cannot be blank");
            }
            user.setFullName(request.fullName().trim());
        }
        if (request.mobileNumber() != null && !request.mobileNumber().equals(user.getMobileNumber())) {
            if (userRepository.existsByMobileNumber(request.mobileNumber())) {
                throw new ApiException(HttpStatus.CONFLICT, "MOBILE_ALREADY_REGISTERED",
                        "Mobile number is already registered");
            }
            user.setMobileNumber(request.mobileNumber());
            user.setMobileVerified(false);
        }
        return toResponse(shopkeeper);
    }

    private Shopkeeper findProfile(Long userId) {
        return shopkeeperRepository.findByUser_Id(userId).orElseThrow(this::profileNotFound);
    }

    private ShopkeeperProfileResponse toResponse(Shopkeeper shopkeeper) {
        User user = shopkeeper.getUser();
        Set<String> roles = user.getRoles().stream().map(role -> role.getRoleName())
                .collect(Collectors.toUnmodifiableSet());
        UserResponse userResponse = new UserResponse(user.getId(), user.getFullName(), user.getEmail(),
                user.getMobileNumber(), user.isEmailVerified(), user.isMobileVerified(),
                user.getAccountStatus(), roles);
        return new ShopkeeperProfileResponse(shopkeeper.getId(), shopkeeper.getBusinessName(),
                shopkeeper.getVerificationStatus(), userResponse);
    }

    private ApiException profileNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "SHOPKEEPER_PROFILE_NOT_FOUND",
                "Shopkeeper profile not found");
    }
}
