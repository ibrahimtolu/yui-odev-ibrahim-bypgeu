package com.yui.finance.auth.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Externalized JWT signing and expiration properties bound from {@code app.jwt}.
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        String secret,
        long expirationMs
) {
}
