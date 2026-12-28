package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.dto.request.CustomerRegistrationRequest;
import com.apnidukan.apnidukan.dto.request.ShopkeeperRegistrationRequest;
import com.apnidukan.apnidukan.dto.request.UpdateUserRequest;
import com.apnidukan.apnidukan.dto.response.AuthResponse;
import com.apnidukan.apnidukan.dto.response.UserResponse;
import com.apnidukan.apnidukan.entity.CustomerProfile;
import com.apnidukan.apnidukan.entity.RefreshToken;
import com.apnidukan.apnidukan.entity.Role;
import com.apnidukan.apnidukan.entity.Shopkeeper;
import com.apnidukan.apnidukan.entity.User;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.repository.CustomerProfileRepository;
import com.apnidukan.apnidukan.repository.RefreshTokenRepository;
import com.apnidukan.apnidukan.repository.RoleRepository;
import com.apnidukan.apnidukan.repository.ShopkeeperRepository;
import com.apnidukan.apnidukan.repository.UserRepository;
import com.apnidukan.apnidukan.security.JwtTokenProvider;
import com.apnidukan.apnidukan.security.UserPrincipal;
import com.apnidukan.apnidukan.dto.request.LoginRequest;
import com.apnidukan.apnidukan.dto.request.RefreshRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final ShopkeeperRepository shopkeeperRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final OtpService otpService;
    private final Duration refreshTokenTtl;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(UserRepository userRepository,
                       RoleRepository roleRepository,
                       CustomerProfileRepository customerProfileRepository,
                       ShopkeeperRepository shopkeeperRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtTokenProvider jwtTokenProvider,
                       OtpService otpService,
                       @Value("${auth.jwt.refresh-token-ttl:P30D}") Duration refreshTokenTtl) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.customerProfileRepository = customerProfileRepository;
        this.shopkeeperRepository = shopkeeperRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtTokenProvider = jwtTokenProvider;
        this.otpService = otpService;
        this.refreshTokenTtl = refreshTokenTtl;
    }

    @Transactional
    public void registerCustomer(CustomerRegistrationRequest request) {
        User user = createUser(request.fullName(), request.email(), request.mobileNumber(), request.password(), "CUSTOMER");
        customerProfileRepository.save(newCustomerProfile(user));
        otpService.issue(user, OtpService.EMAIL_VERIFICATION, false);
    }

    @Transactional
    public void registerShopkeeper(ShopkeeperRegistrationRequest request) {
        User user = createUser(request.fullName(), request.email(), request.mobileNumber(), request.password(), "SHOPKEEPER");
        Shopkeeper shopkeeper = new Shopkeeper();
        shopkeeper.setUser(user);
        shopkeeper.setBusinessName(request.businessName() == null ? null : request.businessName().trim());
        shopkeeper.setVerificationStatus("PENDING");
        shopkeeperRepository.save(shopkeeper);
        otpService.issue(user, OtpService.EMAIL_VERIFICATION, false);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password");
        }
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.password()));
        } catch (AuthenticationException exception) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password");
        }

        User user = userRepository.findByEmail(email).orElseThrow(() ->
                new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password"));
        if (!user.isEmailVerified()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED", "Verify your email before signing in");
        }
        if (!"ACTIVE".equals(user.getAccountStatus())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_INACTIVE", "This account is not active");
        }
        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        return createAuthResponse(user, principal);
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        String tokenHash = hashRefreshToken(request.refreshToken());
        RefreshToken oldToken = refreshTokenRepository.findByTokenHashAndRevokedAtIsNull(tokenHash)
                .orElseThrow(() -> invalidRefreshToken());
        LocalDateTime now = nowUtc();
        if (!oldToken.getExpiresAt().isAfter(now)) {
            throw invalidRefreshToken();
        }
        User user = userRepository.findWithRolesById(oldToken.getUser().getId())
                .orElseThrow(() -> invalidRefreshToken());
        if (!user.isEmailVerified() || !"ACTIVE".equals(user.getAccountStatus())) {
            throw invalidRefreshToken();
        }
        oldToken.setRevokedAt(now);
        UserPrincipal principal = principalFor(user, null);
        return createAuthResponse(user, principal);
    }

    @Transactional
    public void logout(UserPrincipal principal) {
        if (principal.refreshTokenId() == null) {
            return;
        }
        refreshTokenRepository.findLockedById(principal.refreshTokenId()).ifPresent(token -> {
            if (token.getUser().getId().equals(principal.id()) && token.getRevokedAt() == null) {
                token.setRevokedAt(nowUtc());
            }
        });
    }

    @Transactional(readOnly = true)
    public UserResponse currentUser(Long userId) {
        User user = userRepository.findWithRolesById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User not found"));
        return toUserResponse(user);
    }

    @Transactional
    public UserResponse updateCurrentUser(Long userId, UpdateUserRequest request) {
        User user = userRepository.findWithRolesById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User not found"));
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
        return toUserResponse(user);
    }

    private User createUser(String fullName, String email, String mobileNumber, String password, String roleName) {
        String normalizedEmail = normalizeEmail(email);
        String normalizedMobile = mobileNumber.trim();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_ALREADY_REGISTERED", "Email is already registered");
        }
        if (userRepository.existsByMobileNumber(normalizedMobile)) {
            throw new ApiException(HttpStatus.CONFLICT, "MOBILE_ALREADY_REGISTERED",
                    "Mobile number is already registered");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PASSWORD_POLICY_FAILED",
                    "Password exceeds the supported maximum length");
        }
        Role role = roleRepository.findByRoleName(roleName).orElseThrow(() ->
                new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "ROLE_CONFIGURATION_ERROR",
                        "Required account role is not configured"));
        User user = new User();
        user.setFullName(fullName.trim());
        user.setEmail(normalizedEmail);
        user.setMobileNumber(normalizedMobile);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setAccountStatus("PENDING_VERIFICATION");
        user.setEmailVerified(false);
        user.setMobileVerified(false);
        user.setRoles(new java.util.HashSet<>(Set.of(role)));
        return userRepository.saveAndFlush(user);
    }

    private CustomerProfile newCustomerProfile(User user) {
        CustomerProfile profile = new CustomerProfile();
        profile.setUser(user);
        return profile;
    }

    private AuthResponse createAuthResponse(User user, UserPrincipal principal) {
        String refreshTokenValue = newRefreshTokenValue();
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setTokenHash(hashRefreshToken(refreshTokenValue));
        refreshToken.setExpiresAt(nowUtc().plus(refreshTokenTtl));
        refreshToken = refreshTokenRepository.saveAndFlush(refreshToken);
        String accessToken = jwtTokenProvider.createAccessToken(
                principalFor(user, refreshToken.getId()), refreshToken.getId());
        return new AuthResponse(accessToken, refreshTokenValue, "Bearer",
                jwtTokenProvider.getAccessTokenExpiry(), toUserResponse(user));
    }

    private UserPrincipal principalFor(User user, Long refreshTokenId) {
        return new UserPrincipal(user.getId(), user.getEmail(), user.getPasswordHash(), user.getAccountStatus(),
                user.isEmailVerified(), user.getRoles().stream().map(Role::getRoleName).collect(Collectors.toSet()),
                refreshTokenId);
    }

    private UserResponse toUserResponse(User user) {
        return new UserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getMobileNumber(),
                user.isEmailVerified(), user.isMobileVerified(), user.getAccountStatus(),
                user.getRoles().stream().map(Role::getRoleName).collect(Collectors.toUnmodifiableSet()));
    }

    private String newRefreshTokenValue() {
        byte[] bytes = new byte[48];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hashRefreshToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Unable to process refresh token", exception);
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    private ApiException invalidRefreshToken() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN", "Refresh token is invalid");
    }
}
