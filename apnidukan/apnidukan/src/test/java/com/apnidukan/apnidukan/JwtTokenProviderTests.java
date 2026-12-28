package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.security.JwtTokenProvider;
import com.apnidukan.apnidukan.security.UserPrincipal;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Base64;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderTests {
    private final String secret = Base64.getEncoder().encodeToString(
            "01234567890123456789012345678901".getBytes());

    @Test
    void signsAndParsesAccessTokenClaims() {
        JwtTokenProvider provider = new JwtTokenProvider(secret, Duration.ofMinutes(15));
        UserPrincipal principal = new UserPrincipal(3L, "user@example.com", null,
                "ACTIVE", true, Set.of("CUSTOMER"), 44L);

        String token = provider.createAccessToken(principal, 44L);
        UserPrincipal parsed = provider.parseAccessToken(token);

        assertThat(parsed.id()).isEqualTo(3L);
        assertThat(parsed.email()).isEqualTo("user@example.com");
        assertThat(parsed.roles()).containsExactly("CUSTOMER");
        assertThat(parsed.refreshTokenId()).isEqualTo(44L);
    }

    @Test
    void rejectsSigningSecretShorterThan256Bits() {
        String shortSecret = Base64.getEncoder().encodeToString("short".getBytes());
        assertThatThrownBy(() -> new JwtTokenProvider(shortSecret, Duration.ofMinutes(15)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
