package com.apnidukan.apnidukan.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;

@Component
public class JwtTokenProvider {
    private final SecretKey signingKey;
    private final Duration accessTokenTtl;

    public JwtTokenProvider(
            @Value("${auth.jwt.secret}") String secret,
            @Value("${auth.jwt.access-token-ttl:PT15M}") Duration accessTokenTtl) {
        try {
            this.signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("JWT_SECRET must be a Base64-encoded key of at least 256 bits");
        }
        this.accessTokenTtl = accessTokenTtl;
    }

    public String createAccessToken(UserPrincipal user, Long refreshTokenId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.email())
                .claim("userId", user.id())
                .claim("roles", user.roles())
                .claim("refreshTokenId", refreshTokenId)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(accessTokenTtl)))
                .signWith(signingKey)
                .compact();
    }

    public UserPrincipal parseAccessToken(String token) {
        Claims claims = Jwts.parser().verifyWith(signingKey).build()
                .parseSignedClaims(token).getPayload();
        List<?> roleClaims = claims.get("roles", List.class);
        java.util.Set<String> roles = roleClaims.stream().map(String::valueOf)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        Number userId = claims.get("userId", Number.class);
        Number refreshTokenId = claims.get("refreshTokenId", Number.class);
        return new UserPrincipal(userId.longValue(), claims.getSubject(), null,
                "ACTIVE", true, roles, refreshTokenId == null ? null : refreshTokenId.longValue());
    }

    public Instant getAccessTokenExpiry() {
        return Instant.now().plus(accessTokenTtl);
    }
}
