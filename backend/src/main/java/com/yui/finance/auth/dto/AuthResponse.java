package com.yui.finance.auth.dto;

import com.yui.finance.auth.domain.Role;

/**
 * Authentication response carrying the JWT token and user identity summary.
 */
public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresInMs,
        Long userId,
        Long customerId,
        String email,
        String fullName,
        Role role
) {
}
