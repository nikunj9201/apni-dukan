package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.dto.request.CustomerRegistrationRequest;
import com.apnidukan.apnidukan.dto.request.LoginRequest;
import com.apnidukan.apnidukan.dto.request.RefreshRequest;
import com.apnidukan.apnidukan.dto.request.ShopkeeperRegistrationRequest;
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
import com.apnidukan.apnidukan.service.AuthService;
import com.apnidukan.apnidukan.service.OtpService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTests {
    @Mock private UserRepository userRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private CustomerProfileRepository customerProfileRepository;
    @Mock private ShopkeeperRepository shopkeeperRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private OtpService otpService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, roleRepository, customerProfileRepository,
                shopkeeperRepository, refreshTokenRepository, passwordEncoder, authenticationManager,
                jwtTokenProvider, otpService, Duration.ofDays(30));
    }

    @Test
    void customerRegistrationPersistsRoleProfileAndOnlyHashedPassword() {
        Role role = role("CUSTOMER");
        when(roleRepository.findByRoleName("CUSTOMER")).thenReturn(Optional.of(role));
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(41L);
            return saved;
        });
        when(passwordEncoder.encode("VerySecurePass!9")).thenReturn("bcrypt-hash");

        authService.registerCustomer(new CustomerRegistrationRequest("  Ada Customer  ",
                "ADA@example.com", "+919876543210", "VerySecurePass!9"));

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(userCaptor.capture());
        User user = userCaptor.getValue();
        assertThat(user.getFullName()).isEqualTo("Ada Customer");
        assertThat(user.getEmail()).isEqualTo("ada@example.com");
        assertThat(user.getPasswordHash()).isEqualTo("bcrypt-hash");
        assertThat(user.getAccountStatus()).isEqualTo("PENDING_VERIFICATION");
        assertThat(user.isEmailVerified()).isFalse();
        assertThat(user.getRoles()).containsExactly(role);
        ArgumentCaptor<CustomerProfile> profileCaptor = ArgumentCaptor.forClass(CustomerProfile.class);
        verify(customerProfileRepository).save(profileCaptor.capture());
        assertThat(profileCaptor.getValue().getUser()).isSameAs(user);
        verify(otpService).issue(user, OtpService.EMAIL_VERIFICATION, false);
    }

    @Test
    void duplicateEmailAndMobileAreRejectedBeforeUserCreation() {
        when(userRepository.existsByEmail("taken@example.com")).thenReturn(true);
        assertThatThrownBy(() -> authService.registerCustomer(new CustomerRegistrationRequest(
                "Test User", "taken@example.com", "+919876543210", "VerySecurePass!9")))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).getStatus()).isEqualTo(HttpStatus.CONFLICT));
        verify(userRepository, never()).saveAndFlush(any());

        when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
        when(userRepository.existsByMobileNumber("+919876543210")).thenReturn(true);
        assertThatThrownBy(() -> authService.registerCustomer(new CustomerRegistrationRequest(
                "Test User", "new@example.com", "+919876543210", "VerySecurePass!9")))
                .isInstanceOf(ApiException.class);
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void shopkeeperRegistrationDoesNotCreateAnApprovedShop() {
        Role role = role("SHOPKEEPER");
        when(roleRepository.findByRoleName("SHOPKEEPER")).thenReturn(Optional.of(role));
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(42L);
            return saved;
        });
        when(passwordEncoder.encode("VerySecurePass!9")).thenReturn("bcrypt-hash");

        authService.registerShopkeeper(new ShopkeeperRegistrationRequest("Shop Owner",
                "owner@example.com", "+919876543211", "VerySecurePass!9", "Fresh Foods"));

        ArgumentCaptor<Shopkeeper> shopkeeperCaptor = ArgumentCaptor.forClass(Shopkeeper.class);
        verify(shopkeeperRepository).save(shopkeeperCaptor.capture());
        assertThat(shopkeeperCaptor.getValue().getVerificationStatus()).isEqualTo("PENDING");
        assertThat(shopkeeperCaptor.getValue().getBusinessName()).isEqualTo("Fresh Foods");
        verifyNoInteractions(customerProfileRepository);
        verify(otpService).issue(any(User.class), eq(OtpService.EMAIL_VERIFICATION), eq(false));
    }

    @Test
    void loginIssuesJwtAndOpaqueRefreshTokenForVerifiedActiveUser() {
        User user = activeUser();
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(principal(user, null));
        doReturn(authentication).when(authenticationManager).authenticate(any());
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(refreshTokenRepository.saveAndFlush(any(RefreshToken.class))).thenAnswer(invocation -> {
            RefreshToken token = invocation.getArgument(0);
            token.setId(900L);
            return token;
        });
        when(jwtTokenProvider.createAccessToken(any(UserPrincipal.class), eq(900L))).thenReturn("signed-access");
        when(jwtTokenProvider.getAccessTokenExpiry()).thenReturn(Instant.now().plusSeconds(900));

        var response = authService.login(new LoginRequest(user.getEmail(), "password"));

        assertThat(response.accessToken()).isEqualTo("signed-access");
        assertThat(response.refreshToken()).isNotBlank().doesNotContain("signed-access");
        assertThat(response.user().roles()).containsExactly("CUSTOMER");
        ArgumentCaptor<RefreshToken> tokenCaptor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).saveAndFlush(tokenCaptor.capture());
        assertThat(tokenCaptor.getValue().getTokenHash()).isNotEqualTo(response.refreshToken());
    }

    @Test
    void loginRejectsBadCredentialsAndUnverifiedAccounts() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));
        assertThatThrownBy(() -> authService.login(new LoginRequest("person@example.com", "wrong")))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));

        User unverified = activeUser();
        unverified.setEmailVerified(false);
        Authentication authentication = mock(Authentication.class);
        doReturn(authentication).when(authenticationManager).authenticate(any());
        when(userRepository.findByEmail(unverified.getEmail())).thenReturn(Optional.of(unverified));
        assertThatThrownBy(() -> authService.login(new LoginRequest(unverified.getEmail(), "password")))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void refreshRotatesTokenAndLogoutRevokesItsCurrentRefreshToken() throws Exception {
        User user = activeUser();
        RefreshToken oldToken = new RefreshToken();
        oldToken.setId(900L);
        oldToken.setUser(user);
        oldToken.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusDays(1));
        oldToken.setTokenHash(hash("old-opaque-token"));
        when(refreshTokenRepository.findByTokenHashAndRevokedAtIsNull(hash("old-opaque-token")))
                .thenReturn(Optional.of(oldToken));
        when(userRepository.findWithRolesById(user.getId())).thenReturn(Optional.of(user));
        when(refreshTokenRepository.saveAndFlush(any(RefreshToken.class))).thenAnswer(invocation -> {
            RefreshToken token = invocation.getArgument(0);
            token.setId(901L);
            return token;
        });
        when(jwtTokenProvider.createAccessToken(any(UserPrincipal.class), eq(901L))).thenReturn("rotated-access");
        when(jwtTokenProvider.getAccessTokenExpiry()).thenReturn(Instant.now().plusSeconds(900));

        var response = authService.refresh(new RefreshRequest("old-opaque-token"));
        assertThat(oldToken.getRevokedAt()).isNotNull();
        assertThat(response.refreshToken()).isNotEqualTo("old-opaque-token");

        RefreshToken current = new RefreshToken();
        current.setId(901L);
        current.setUser(user);
        when(refreshTokenRepository.findLockedById(901L)).thenReturn(Optional.of(current));
        authService.logout(principal(user, 901L));
        assertThat(current.getRevokedAt()).isNotNull();
    }

    private User activeUser() {
        User user = new User();
        user.setId(23L);
        user.setEmail("customer@example.com");
        user.setFullName("Test Customer");
        user.setPasswordHash("bcrypt");
        user.setAccountStatus("ACTIVE");
        user.setEmailVerified(true);
        user.setRoles(new HashSet<>(Set.of(role("CUSTOMER"))));
        return user;
    }

    private Role role(String name) {
        Role role = new Role();
        role.setId(1L);
        role.setRoleName(name);
        return role;
    }

    private UserPrincipal principal(User user, Long refreshTokenId) {
        return new UserPrincipal(user.getId(), user.getEmail(), user.getPasswordHash(),
                user.getAccountStatus(), user.isEmailVerified(),
                Set.of("CUSTOMER"), refreshTokenId);
    }

    private String hash(String token) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
    }
}
