package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.entity.EmailOtp;
import com.apnidukan.apnidukan.entity.User;
import com.apnidukan.apnidukan.notification.EmailDeliveryEvent;
import com.apnidukan.apnidukan.repository.EmailOtpRepository;
import com.apnidukan.apnidukan.repository.RefreshTokenRepository;
import com.apnidukan.apnidukan.repository.UserRepository;
import com.apnidukan.apnidukan.service.OtpHashingService;
import com.apnidukan.apnidukan.service.OtpService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OtpServiceTests {
    private static final String SECRET = java.util.Base64.getEncoder()
            .encodeToString("01234567890123456789012345678901".getBytes());

    @Mock private EmailOtpRepository otpRepository;
    @Mock private UserRepository userRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private PasswordEncoder passwordEncoder;

    private OtpHashingService hashingService;
    private OtpService otpService;

    @BeforeEach
    void setUp() {
        hashingService = new OtpHashingService(SECRET);
        otpService = new OtpService(otpRepository, userRepository, refreshTokenRepository, hashingService,
                eventPublisher, passwordEncoder, 6, 5, Duration.ofMinutes(5), Duration.ofSeconds(60), 12);
    }

    @Test
    void emailVerificationConsumesOtpAndActivatesUser() {
        User user = user(false);
        EmailOtp otp = otp(user, OtpService.EMAIL_VERIFICATION, "123456");
        when(userRepository.findLockedByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(otpRepository.findFirstByUser_IdAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(
                user.getId(), OtpService.EMAIL_VERIFICATION)).thenReturn(Optional.of(otp));

        assertThat(otpService.verifyEmail(user.getEmail(), "123456")).isTrue();
        assertThat(user.isEmailVerified()).isTrue();
        assertThat(user.getAccountStatus()).isEqualTo("ACTIVE");
        assertThat(otp.getVerifiedAt()).isNotNull();
        assertThat(otp.getConsumedAt()).isNotNull();
        verify(eventPublisher).publishEvent(any(EmailDeliveryEvent.class));
    }

    @Test
    void invalidAndExpiredOtpDoNotVerifyTheAccountAndInvalidAttemptsAreCounted() {
        User user = user(false);
        EmailOtp otp = otp(user, OtpService.EMAIL_VERIFICATION, "123456");
        when(userRepository.findLockedByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(otpRepository.findFirstByUser_IdAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(
                user.getId(), OtpService.EMAIL_VERIFICATION)).thenReturn(Optional.of(otp));

        assertThat(otpService.verifyEmail(user.getEmail(), "000000")).isFalse();
        assertThat(otp.getAttemptCount()).isEqualTo(1);
        assertThat(user.isEmailVerified()).isFalse();

        otp.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).minusSeconds(1));
        assertThat(otpService.verifyEmail(user.getEmail(), "123456")).isFalse();
        assertThat(user.isEmailVerified()).isFalse();
    }

    @Test
    void otpIssuePersistsHashAndPublishesPlainCodeOnlyForEmailDelivery() {
        User user = user(false);
        when(userRepository.findLockedById(user.getId())).thenReturn(Optional.of(user));

        otpService.issue(user, OtpService.EMAIL_VERIFICATION, false);

        ArgumentCaptor<EmailOtp> otpCaptor = ArgumentCaptor.forClass(EmailOtp.class);
        verify(otpRepository).save(otpCaptor.capture());
        ArgumentCaptor<EmailDeliveryEvent> eventCaptor = ArgumentCaptor.forClass(EmailDeliveryEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(otpCaptor.getValue().getOtpHash()).isNotBlank();
        assertThat(otpCaptor.getValue().getOtpHash()).isNotEqualTo(eventCaptor.getValue().messageValue());
        assertThat(eventCaptor.getValue().messageValue()).matches("[0-9]{6}");
        assertThat(otpCaptor.getValue().getExpiresAt())
                .isAfter(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(4));
    }

    @Test
    void resendCooldownDoesNotCreateAnotherOtpOrSendAnotherEmail() {
        User user = user(false);
        EmailOtp previous = new EmailOtp();
        previous.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC).minusSeconds(30));
        when(userRepository.findLockedByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(otpRepository.findFirstByUser_IdAndPurposeOrderByCreatedAtDesc(
                user.getId(), OtpService.EMAIL_VERIFICATION)).thenReturn(Optional.of(previous));

        otpService.resendRegistrationOtp(user.getEmail());

        verify(otpRepository, never()).save(any(EmailOtp.class));
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void passwordResetConsumesOtpChangesHashAndRevokesRefreshTokens() {
        User user = user(true);
        EmailOtp otp = otp(user, OtpService.PASSWORD_RESET, "654321");
        when(userRepository.findLockedByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(otpRepository.findFirstByUser_IdAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(
                user.getId(), OtpService.PASSWORD_RESET)).thenReturn(Optional.of(otp));
        when(passwordEncoder.encode("NewSecurePass!8")).thenReturn("new-bcrypt-hash");

        assertThat(otpService.resetPassword(user.getEmail(), "654321", "NewSecurePass!8")).isTrue();
        assertThat(user.getPasswordHash()).isEqualTo("new-bcrypt-hash");
        assertThat(otp.getConsumedAt()).isNotNull();
        verify(refreshTokenRepository).revokeAllForUser(user.getId());
        verify(eventPublisher).publishEvent(any(EmailDeliveryEvent.class));
    }

    private User user(boolean verified) {
        User user = new User();
        user.setId(12L);
        user.setEmail("otp-user@example.com");
        user.setFullName("OTP User");
        user.setAccountStatus(verified ? "ACTIVE" : "PENDING_VERIFICATION");
        user.setEmailVerified(verified);
        return user;
    }

    private EmailOtp otp(User user, String purpose, String code) {
        EmailOtp otp = new EmailOtp();
        otp.setUser(user);
        otp.setPurpose(purpose);
        otp.setOtpHash(hashingService.hash(user.getId(), purpose, code));
        otp.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5));
        otp.setAttemptCount(0);
        return otp;
    }
}
