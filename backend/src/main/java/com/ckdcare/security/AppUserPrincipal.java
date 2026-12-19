package com.ckdcare.security;

import com.ckdcare.user.AppUser;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serial;
import java.util.Collection;
import java.util.List;

/** Authenticated user stored in the HTTP session (kept small and serializable). */
public class AppUserPrincipal implements UserDetails {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Long id;
    private final String username;
    private final String passwordHash;
    private final String fullName;
    private final AppUser.Role role;
    private final AppUser.Status status;

    public AppUserPrincipal(AppUser user) {
        this.id = user.getId();
        this.username = user.getUsername();
        this.passwordHash = user.getPasswordHash();
        this.fullName = user.getFullName();
        this.role = user.getRole();
        this.status = user.getStatus();
    }

    public Long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public AppUser.Role getRole() {
        return role;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return username;
    }

    /** Pending accounts cannot sign in until an administrator approves them (FR-1). */
    @Override
    public boolean isEnabled() {
        return status == AppUser.Status.APPROVED;
    }

    @Override
    public boolean isAccountNonLocked() {
        return status != AppUser.Status.REJECTED && status != AppUser.Status.DISABLED;
    }
}
