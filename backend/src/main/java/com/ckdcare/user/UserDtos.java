package com.ckdcare.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class UserDtos {

    private UserDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "Enter your username") String username,
            @NotBlank(message = "Enter your password") String password) {
    }

    public record SignupRequest(
            @NotBlank(message = "Choose a username")
            @Size(min = 3, max = 60, message = "Username must be 3–60 characters")
            @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "Use letters, numbers, dots, dashes or underscores")
            String username,
            @NotBlank(message = "Choose a password")
            @Size(min = 8, max = 100, message = "Password must be at least 8 characters")
            String password,
            @NotBlank(message = "Enter your full name") @Size(max = 120) String fullName,
            @Email(message = "Enter a valid email address") @Size(max = 160) String email,
            @NotNull(message = "Choose the role you are requesting") AppUser.Role requestedRole) {
    }

    public record MeResponse(Long id, String username, String fullName, AppUser.Role role) {
    }

    public record UserSummary(Long id, String username, String fullName, String email, AppUser.Role role,
                              AppUser.Status status, Instant createdAt, String decidedBy, Instant decidedAt) {

        static UserSummary of(AppUser u) {
            return new UserSummary(u.getId(), u.getUsername(), u.getFullName(), u.getEmail(), u.getRole(), u.getStatus(),
                    u.getCreatedAt(), u.getDecidedBy() == null ? null : u.getDecidedBy().getFullName(), u.getDecidedAt());
        }
    }

    public record RoleChange(@NotNull(message = "Choose a role") AppUser.Role role) {
    }
}
