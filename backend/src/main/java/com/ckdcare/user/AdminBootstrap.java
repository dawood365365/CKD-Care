package com.ckdcare.user;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates the first administrator from environment variables when no approved admin exists. */
@Component
@Order(1)
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;

    public AdminBootstrap(AppUserRepository users, PasswordEncoder passwordEncoder,
                          @Value("${ckd.admin.username:}") String username,
                          @Value("${ckd.admin.password:}") String password) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.username = username;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByRoleAndStatus(AppUser.Role.ADMIN, AppUser.Status.APPROVED)) {
            return;
        }
        if (username.isBlank() || password.isBlank()) {
            log.warn("No administrator exists. Set CKD_ADMIN_USERNAME and CKD_ADMIN_PASSWORD to create one.");
            return;
        }
        if (users.existsByUsernameIgnoreCase(username)) {
            log.warn("Cannot bootstrap administrator: username '{}' is already used by a non-admin account", username);
            return;
        }
        AppUser admin = new AppUser();
        admin.setUsername(username);
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setFullName("System administrator");
        admin.setRole(AppUser.Role.ADMIN);
        admin.setStatus(AppUser.Status.APPROVED);
        users.save(admin);
        log.info("Bootstrap administrator '{}' created", username);
    }
}
