package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.entity.EmailOtp;
import com.apnidukan.apnidukan.entity.User;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.notification.EmailDeliveryEvent;
import com.apnidukan.apnidukan.repository.EmailOtpRepository;
import com.apnidukan.apnidukan.repository.RefreshTokenRepository;
import com.apnidukan.apnidukan.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;

@Service
public class OtpService {
    public static final String EMAIL_VERIFICATION = "EMAIL_VERIFICATION";
    public static final String PASSWORD_RESET = "PASSWORD_RESET";

    private final EmailOtpRepository otpRepository;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final OtpHashingService otpHashingService;
    private final ApplicationEventPublisher eventPublisher;
    private final PasswordEncoder passwordEncoder;
    private final int otpLength;
    private final int maxAttempts;
    private final Duration otpExpiry;
    private final Duration resendCooldown;
    private final int passwordMinimumLength;
    private final SecureRandom secureRandom = new SecureRandom();

    public OtpService(EmailOtpRepository otpRepository,
                      UserRepository userRepository,
                      RefreshTokenRepository refreshTokenRepository,
                      OtpHashingService otpHashingService,
                      ApplicationEventPublisher eventPublisher,
                      PasswordEncoder passwordEncoder,
                      @Value("${auth.otp.length:6}") int otpLength,
                      @Value("${auth.otp.max-attempts:5}") int maxAttempts,
                      @Value("${auth.otp.expiry:PT5M}") Duration otpExpiry,
                      @Value("${auth.otp.resend-cooldown:PT60S}") Duration resendCooldown,
                      @Value("${auth.password.minimum-length:12}") int passwordMinimumLength) {
        this.otpRepository = otpRepository;
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.otpHashingService = otpHashingService;
        this.eventPublisher = eventPublisher;
        this.passwordEncoder = passwordEncoder;
        this.otpLength = otpLength;
        this.maxAttempts = maxAttempts;
        this.otpExpiry = otpExpiry;
        this.resendCooldown = resendCooldown;
        this.passwordMinimumLength = passwordMinimumLength;
    }

    @Transactional
    public boolean issue(User user, String purpose, boolean enforceCooldown) {
        user = userRepository.findLockedById(user.getId()).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "ACCOUNT_NOT_FOUND", "Account not found"));
        if (enforceCooldown && isCoolingDown(user, purpose)) {
            return false;
        }
        LocalDateTime now = nowUtc();
        otpRepository.expireActiveOtps(user.getId(), purpose, now);
        if (otpLength < 4 || otpLength > 9) {
            throw new IllegalStateException("auth.otp.length must be between 4 and 9");
        }
        int value = secureRandom.nextInt((int) Math.pow(10, otpLength));
        String otp = String.format(Locale.ROOT, "%0" + otpLength + "d", value);
        EmailOtp emailOtp = new EmailOtp();
        emailOtp.setUser(user);
        emailOtp.setPurpose(purpose);
        emailOtp.setOtpHash(otpHashingService.hash(user.getId(), purpose, otp));
        emailOtp.setExpiresAt(now.plus(otpExpiry));
        emailOtp.setAttemptCount(0);
        otpRepository.save(emailOtp);

        String template = PASSWORD_RESET.equals(purpose) ? "password-reset-otp.html" : "registration-otp.html";
        String subject = PASSWORD_RESET.equals(purpose) ? "Reset your Apni Dukan password" : "Verify your Apni Dukan email";
        eventPublisher.publishEvent(new EmailDeliveryEvent(user.getEmail(), subject, template, user.getFullName(),
                otp, purpose));
        return true;
    }

    @Transactional
    public boolean verifyEmail(String email, String otp) {
        User user = userRepository.findLockedByEmail(normalizeEmail(email)).orElse(null);
        if (user == null || user.isEmailVerified()) {
            return false;
        }
        EmailOtp currentOtp = findUsableOtp(user, EMAIL_VERIFICATION, otp, true);
        if (currentOtp == null) {
            return false;
        }
        LocalDateTime now = nowUtc();
        currentOtp.setVerifiedAt(now);
        currentOtp.setConsumedAt(now);
        user.setEmailVerified(true);
        user.setAccountStatus("ACTIVE");
        eventPublisher.publishEvent(new EmailDeliveryEvent(user.getEmail(), "Your Apni Dukan email is verified",
                "registration-confirmation.html", user.getFullName(), "", "REGISTRATION_CONFIRMED"));
        return true;
    }

    @Transactional
    public void resendRegistrationOtp(String email) {
        User user = userRepository.findLockedByEmail(normalizeEmail(email)).orElse(null);
        if (user == null || user.isEmailVerified() || isCoolingDown(user, EMAIL_VERIFICATION)) {
            return;
        }
        issue(user, EMAIL_VERIFICATION, true);
    }

    @Transactional
    public void requestPasswordReset(String email) {
        User user = userRepository.findLockedByEmail(normalizeEmail(email)).orElse(null);
        if (user == null || !user.isEmailVerified() || !"ACTIVE".equals(user.getAccountStatus())) {
            return;
        }
        issue(user, PASSWORD_RESET, true);
    }

    @Transactional
    public boolean verifyPasswordResetOtp(String email, String otp) {
        User user = userRepository.findLockedByEmail(normalizeEmail(email)).orElse(null);
        if (user == null) {
            return false;
        }
        EmailOtp currentOtp = findUsableOtp(user, PASSWORD_RESET, otp, true);
        if (currentOtp == null) {
            return false;
        }
        if (currentOtp.getVerifiedAt() == null) {
            currentOtp.setVerifiedAt(nowUtc());
        }
        return true;
    }

    @Transactional
    public boolean resetPassword(String email, String otp, String newPassword) {
        User user = userRepository.findLockedByEmail(normalizeEmail(email)).orElse(null);
        if (user == null) {
            return false;
        }
        EmailOtp currentOtp = findUsableOtp(user, PASSWORD_RESET, otp, true);
        if (currentOtp == null) {
            return false;
        }
        if (newPassword.getBytes(StandardCharsets.UTF_8).length > 72
                || newPassword.length() < passwordMinimumLength) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PASSWORD_POLICY_FAILED",
                    "Password does not meet the password policy");
        }
        LocalDateTime now = nowUtc();
        currentOtp.setVerifiedAt(now);
        currentOtp.setConsumedAt(now);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        otpRepository.expireActiveOtps(user.getId(), EMAIL_VERIFICATION, now);
        otpRepository.expireActiveOtps(user.getId(), PASSWORD_RESET, now);
        refreshTokenRepository.revokeAllForUser(user.getId());
        eventPublisher.publishEvent(new EmailDeliveryEvent(user.getEmail(), "Your Apni Dukan password was changed",
                "password-changed.html", user.getFullName(), "", "PASSWORD_CHANGED"));
        return true;
    }

    private EmailOtp findUsableOtp(User user, String purpose, String otp, boolean countFailures) {
        EmailOtp candidate = otpRepository
                .findFirstByUser_IdAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(user.getId(), purpose)
                .orElse(null);
        if (candidate == null || candidate.getConsumedAt() != null
                || !candidate.getExpiresAt().isAfter(nowUtc())
                || candidate.getAttemptCount() >= maxAttempts) {
            return null;
        }
        if (otp.length() != otpLength || !otpHashingService.matches(user.getId(), purpose, otp, candidate.getOtpHash())) {
            if (countFailures) {
                candidate.setAttemptCount(candidate.getAttemptCount() + 1);
            }
            return null;
        }
        return candidate;
    }

    private boolean isCoolingDown(User user, String purpose) {
        return otpRepository.findFirstByUser_IdAndPurposeOrderByCreatedAtDesc(user.getId(), purpose)
                .map(previous -> previous.getCreatedAt() != null
                        && previous.getCreatedAt().plus(resendCooldown).isAfter(nowUtc()))
                .orElse(false);
    }

    private LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
