package com.yui.finance.auth.security;

import com.yui.finance.auth.domain.Role;
import com.yui.finance.common.exception.AccessDeniedBusinessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Helper component for inspecting the authenticated principal and enforcing resource ownership checks.
 */
@Component
public class SecurityUtils {

    public AuthenticatedUser getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new AccessDeniedBusinessException("Oturum bilgisi bulunamadi.");
        }
        return user;
    }

    public boolean isAdmin() {
        return getCurrentUser().getRole() == Role.ADMIN;
    }

    public void requireOwnerOrAdmin(Long customerId) {
        AuthenticatedUser currentUser = getCurrentUser();
        if (currentUser.getRole() == Role.ADMIN) {
            return;
        }
        if (currentUser.getCustomerId() == null || !currentUser.getCustomerId().equals(customerId)) {
            throw new AccessDeniedBusinessException("Sadece kendi musteri/hesap kayitlariniza erisebilirsiniz.");
        }
    }
}
