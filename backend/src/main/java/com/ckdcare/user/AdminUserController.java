package com.ckdcare.user;

import com.ckdcare.user.UserDtos.RoleChange;
import com.ckdcare.user.UserDtos.UserSummary;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Account approvals workspace (administrators only – enforced in SecurityConfig). */
@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final UserAccountService accounts;

    public AdminUserController(UserAccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping
    List<UserSummary> list(@RequestParam(required = false) AppUser.Status status) {
        return accounts.list(status);
    }

    @PostMapping("/{id}/approve")
    UserSummary approve(@PathVariable Long id, @RequestBody(required = false) RoleChange role) {
        return accounts.approve(id, role == null ? null : role.role());
    }

    @PostMapping("/{id}/reject")
    UserSummary reject(@PathVariable Long id) {
        return accounts.reject(id);
    }

    @PostMapping("/{id}/disable")
    UserSummary disable(@PathVariable Long id) {
        return accounts.disable(id);
    }

    @PutMapping("/{id}/role")
    UserSummary changeRole(@PathVariable Long id, @Valid @RequestBody RoleChange change) {
        return accounts.changeRole(id, change.role());
    }
}
