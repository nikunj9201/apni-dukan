package com.apnidukan.apnidukan.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

@Component
public class OtpHashingService {
    private final byte[] pepper;

    public OtpHashingService(@Value("${auth.jwt.secret}") String secret) {
        this.pepper = Base64.getDecoder().decode(secret);
    }

    public String hash(Long userId, String purpose, String otp) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(pepper, "HmacSHA256"));
            byte[] digest = mac.doFinal((userId + ":" + purpose + ":" + otp).getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (java.security.GeneralSecurityException exception) {
            throw new IllegalStateException("Unable to process authentication code", exception);
        }
    }

    public boolean matches(Long userId, String purpose, String otp, String storedHash) {
        byte[] expected = hash(userId, purpose, otp).getBytes(StandardCharsets.UTF_8);
        byte[] actual = storedHash.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, actual);
    }
}
