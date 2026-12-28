package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.request.CustomerRegistrationRequest;
import com.apnidukan.apnidukan.dto.request.EmailRequest;
import com.apnidukan.apnidukan.dto.request.LoginRequest;
import com.apnidukan.apnidukan.dto.request.RefreshRequest;
import com.apnidukan.apnidukan.dto.request.ResetPasswordRequest;
import com.apnidukan.apnidukan.dto.request.ShopkeeperRegistrationRequest;
import com.apnidukan.apnidukan.dto.request.VerifyEmailRequest;
import com.apnidukan.apnidukan.dto.response.AuthResponse;
import com.apnidukan.apnidukan.dto.response.MessageResponse;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.security.UserPrincipal;
import com.apnidukan.apnidukan.service.AuthRateLimiter;
import com.apnidukan.apnidukan.service.AuthService;
import com.apnidukan.apnidukan.service.OtpService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private static final String FORGOT_PASSWORD_MESSAGE =
            "If an eligible account exists, password reset instructions will be sent.";

    private final AuthService authService;
    private final OtpService otpService;
    private final AuthRateLimiter rateLimiter;

    public AuthController(AuthService authService, OtpService otpService, AuthRateLimiter rateLimiter) {
        this.authService = authService;
        this.otpService = otpService;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/register/customer")
    public ResponseEntity<MessageResponse> registerCustomer(
            @Valid @RequestBody CustomerRegistrationRequest request, HttpServletRequest servletRequest) {
        rateLimiter.checkOtpRequest("register-customer", request.email(), servletRequest.getRemoteAddr());
        authService.registerCustomer(request);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(new MessageResponse("Registration received. Check your email for a verification code."));
    }

    @PostMapping("/register/shopkeeper")
    public ResponseEntity<MessageResponse> registerShopkeeper(
            @Valid @RequestBody ShopkeeperRegistrationRequest request, HttpServletRequest servletRequest) {
        rateLimiter.checkOtpRequest("register-shopkeeper", request.email(), servletRequest.getRemoteAddr());
        authService.registerShopkeeper(request);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(new MessageResponse("Registration received. Check your email for a verification code."));
    }

    @PostMapping("/verify-email")
    public MessageResponse verifyEmail(@Valid @RequestBody VerifyEmailRequest request,
                                       HttpServletRequest servletRequest) {
        rateLimiter.checkOtpRequest("verify-email", request.email(), servletRequest.getRemoteAddr());
        if (!otpService.verifyEmail(request.email(), request.otp())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_OR_EXPIRED_OTP",
                    "The verification code is invalid, expired or already used");
        }
        return new MessageResponse("Email verified successfully.");
    }

    @PostMapping("/resend-otp")
    public MessageResponse resendOtp(@Valid @RequestBody EmailRequest request,
                                     HttpServletRequest servletRequest) {
        rateLimiter.checkOtpRequest("resend-otp", request.email(), servletRequest.getRemoteAddr());
        otpService.resendRegistrationOtp(request.email());
        return new MessageResponse("If the account is eligible, a new verification code will be sent.");
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest servletRequest) {
        rateLimiter.checkLogin(request.email(), servletRequest.getRemoteAddr());
        return authService.login(request);
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal UserPrincipal principal) {
        authService.logout(principal);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<MessageResponse> forgotPassword(@Valid @RequestBody EmailRequest request,
                                                           HttpServletRequest servletRequest) {
        rateLimiter.checkOtpRequest("forgot-password", request.email(), servletRequest.getRemoteAddr());
        otpService.requestPasswordReset(request.email());
        return ResponseEntity.accepted().body(new MessageResponse(FORGOT_PASSWORD_MESSAGE));
    }

    @PostMapping("/verify-reset-otp")
    public MessageResponse verifyResetOtp(@Valid @RequestBody VerifyEmailRequest request,
                                          HttpServletRequest servletRequest) {
        rateLimiter.checkOtpRequest("verify-reset-otp", request.email(), servletRequest.getRemoteAddr());
        otpService.verifyPasswordResetOtp(request.email(), request.otp());
        return new MessageResponse("If the code is valid, password reset can proceed.");
    }

    @PostMapping("/reset-password")
    public MessageResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request,
                                         HttpServletRequest servletRequest) {
        rateLimiter.checkOtpRequest("reset-password", request.email(), servletRequest.getRemoteAddr());
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PASSWORDS_DO_NOT_MATCH", "Passwords do not match");
        }
        if (!otpService.resetPassword(request.email(), request.otp(), request.newPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_OR_EXPIRED_OTP",
                    "The reset code is invalid, expired or already used");
        }
        return new MessageResponse("Password changed successfully.");
    }
}
