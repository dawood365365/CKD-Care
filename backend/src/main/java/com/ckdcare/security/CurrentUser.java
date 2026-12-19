package com.ckdcare.security;

import com.ckdcare.common.ApiException;
import com.ckdcare.user.AppUser;
import com.ckdcare.user.AppUserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Access to the signed-in user from services. */
@Component
public class CurrentUser {

    private final AppUserRepository users;

    public CurrentUser(AppUserRepository users) {
        this.users = users;
    }

    public AppUserPrincipal principal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AppUserPrincipal p)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Sign in required");
        }
        return p;
    }

    /** JPA reference to the current user (no query). */
    public AppUser reference() {
        return users.getReferenceById(principal().getId());
    }

    public boolean hasRole(AppUser.Role role) {
        return principal().getRole() == role;
    }
}
