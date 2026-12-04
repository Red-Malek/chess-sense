package com.chesssense.backend.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Optional first administrator, bound from {@code chesssense.security.admin.*}. */
@ConfigurationProperties("chesssense.security.admin")
public record AdminBootstrapProperties(String email, String password, String username) {

    public boolean configured() {
        return email != null && !email.isBlank() && password != null && !password.isBlank();
    }
}
