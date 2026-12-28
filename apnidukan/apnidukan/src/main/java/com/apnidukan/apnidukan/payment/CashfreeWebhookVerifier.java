package com.apnidukan.apnidukan.payment;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;

public final class CashfreeWebhookVerifier {
    private CashfreeWebhookVerifier() {
    }

    public static boolean isValid(String timestamp, String rawBody, String signature, String secret) {
        if (timestamp == null || rawBody == null || signature == null || secret == null || secret.isBlank()) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = mac.doFinal((timestamp + rawBody).getBytes(StandardCharsets.UTF_8));
            byte[] supplied = Base64.getDecoder().decode(signature);
            return MessageDigest.isEqual(expected, supplied);
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            return false;
        }
    }
}
