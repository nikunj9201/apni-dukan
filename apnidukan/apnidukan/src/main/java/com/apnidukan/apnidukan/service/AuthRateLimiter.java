package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.security.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.sql.Timestamp;
import java.util.HexFormat;

@Service
public class AuthRateLimiter {
    private final JdbcTemplate jdbcTemplate;
    private final byte[] key;
    private final int otpRequestLimit;
    private final int loginRequestLimit;
    private final Duration window;

    public AuthRateLimiter(JdbcTemplate jdbcTemplate,
                          @Value("${auth.jwt.secret}") String secret,
                          @Value("${auth.rate-limit.otp-requests:5}") int otpRequestLimit,
                          @Value("${auth.rate-limit.login-requests:10}") int loginRequestLimit,
                          @Value("${auth.rate-limit.window:PT15M}") Duration window) {
        this.jdbcTemplate = jdbcTemplate;
        this.key = java.util.Base64.getDecoder().decode(secret);
        this.otpRequestLimit = otpRequestLimit;
        this.loginRequestLimit = loginRequestLimit;
        this.window = window;
        if (otpRequestLimit < 1 || loginRequestLimit < 1 || window.toSeconds() < 1) {
            throw new IllegalArgumentException("Authentication rate limits must be positive");
        }
    }

    public void checkOtpRequest(String endpoint, String email, String ipAddress) {
        check(endpoint, email, ipAddress, otpRequestLimit);
    }

    public void checkLogin(String email, String ipAddress) {
        check("login", email, ipAddress, loginRequestLimit);
    }

    private void check(String endpoint, String email, String ipAddress, int limit) {
        Instant now = Instant.now();
        long windowSeconds = window.toSeconds();
        Instant windowStart = Instant.ofEpochSecond((now.getEpochSecond() / windowSeconds) * windowSeconds);
        checkBucket(endpoint + ":email:" + email.trim().toLowerCase(), windowStart, limit);
        checkBucket(endpoint + ":ip:" + ipAddress, windowStart, limit);
    }

    private void checkBucket(String value, Instant windowStart, int limit) {
        String bucketKey = keyedHash(value);
        Timestamp start = Timestamp.from(windowStart);
        jdbcTemplate.update("""
                INSERT INTO auth_rate_limit_buckets (bucket_key, window_start, request_count)
                VALUES (?, ?, 1)
                ON DUPLICATE KEY UPDATE request_count = request_count + 1
                """, bucketKey, start);
        Integer count = jdbcTemplate.queryForObject(
                "SELECT request_count FROM auth_rate_limit_buckets WHERE bucket_key = ? AND window_start = ?",
                Integer.class, bucketKey, start);
        if (count != null && count > limit) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED",
                    "Too many requests. Please try again later.");
        }
    }

    private String keyedHash(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException exception) {
            throw new IllegalStateException("Unable to apply authentication rate limit", exception);
        }
    }
}
