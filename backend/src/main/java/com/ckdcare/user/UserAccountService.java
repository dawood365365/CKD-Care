package com.ckdcare.user;

import com.ckdcare.common.ApiException;
import com.ckdcare.security.CurrentUser;
import com.ckdcare.user.UserDtos.SignupRequest;
import com.ckdcare.user.UserDtos.UserSummary;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class UserAccountService {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUser currentUser;

    public UserAccountService(AppUserRepository users, PasswordEncoder passwordEncoder, CurrentUser currentUser) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.currentUser = currentUser;
    }

    /** Staff request access; the account stays PENDING until an administrator approves it (FR-1). */
    @Transactional
    public void signup(SignupRequest req) {
        if (req.requestedRole() == AppUser.Role.ADMIN) {
            throw ApiException.badRequest("ROLE_NOT_REQUESTABLE", "Administrator access cannot be requested");
        }
        if (users.existsByUsernameIgnoreCase(req.username().trim())) {
            throw ApiException.conflict("USERNAME_TAKEN", "That username is already taken");
        }
        AppUser u = new AppUser();
        u.setUsername(req.username().trim());
        u.setPasswordHash(passwordEncoder.encode(req.password()));
        u.setFullName(req.fullName().trim());
        u.setEmail(req.email() == null || req.email().isBlank() ? null : req.email().trim());
        u.setRole(req.requestedRole());
        u.setStatus(AppUser.Status.PENDING);
        users.save(u);
    }

    @Transactional(readOnly = true)
    public List<UserSummary> list(AppUser.Status status) {
        List<AppUser> found = status == null ? users.findAllByOrderByCreatedAtDesc() : users.findByStatusOrderByCreatedAtAsc(status);
        return found.stream().map(UserSummary::of).toList();
    }

    @Transactional
    public UserSummary approve(Long id, AppUser.Role role) {
        AppUser u = otherUser(id);
        if (role != null) {
            u.setRole(role);
        }
        return decide(u, AppUser.Status.APPROVED);
    }

    @Transactional
    public UserSummary reject(Long id) {
        AppUser u = otherUser(id);
        if (u.getStatus() != AppUser.Status.PENDING) {
            throw ApiException.conflict("NOT_PENDING", "Only pending requests can be rejected");
        }
        return decide(u, AppUser.Status.REJECTED);
    }

    @Transactional
    public UserSummary disable(Long id) {
        return decide(otherUser(id), AppUser.Status.DISABLED);
    }

    @Transactional
    public UserSummary changeRole(Long id, AppUser.Role role) {
        AppUser u = otherUser(id);
        u.setRole(role);
        return UserSummary.of(u);
    }

    private UserSummary decide(AppUser u, AppUser.Status status) {
        u.setStatus(status);
        u.setDecidedBy(currentUser.reference());
        u.setDecidedAt(Instant.now());
        return UserSummary.of(u);
    }

    private AppUser otherUser(Long id) {
        if (id.equals(currentUser.principal().getId())) {
            throw ApiException.badRequest("SELF_CHANGE", "You cannot change your own account");
        }
        return users.findById(id).orElseThrow(() -> ApiException.notFound("User"));
    }
}
