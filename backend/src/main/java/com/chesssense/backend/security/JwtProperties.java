package com.chesssense.backend.security;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT settings, bound from {@code chesssense.security.jwt.*}. The secret comes from the
 * JWT_SECRET environment variable and is never committed.
 */
@ConfigurationProperties("chesssense.security.jwt")
public record JwtProperties(String secret, String issuer, String audience, Duration ttl) {

    /** HS256 needs a key of at least 256 bits. */
    public static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET must be set to at least " + MIN_SECRET_BYTES
                + " bytes (for example: openssl rand -base64 48)");
        }
        if (issuer == null || issuer.isBlank()) issuer = "chesssense";
        if (audience == null || audience.isBlank()) audience = "chesssense-web";
        if (ttl == null || ttl.isNegative() || ttl.isZero()) ttl = Duration.ofHours(8);
    }

    public SecretKey secretKey() {
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }
}
