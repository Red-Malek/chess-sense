package com.chesssense.backend.security;

import com.chesssense.backend.entity.Role;
import com.chesssense.backend.entity.User;
import com.chesssense.backend.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the first administrator from ADMIN_EMAIL / ADMIN_PASSWORD when both are set.
 * An existing account with that email is promoted to ADMIN; its password is never changed.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AdminBootstrapProperties properties;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrap(AdminBootstrapProperties properties, UserRepository users, PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!properties.configured()) {
            return;
        }
        String email = properties.email().trim();
        users.findByEmailIgnoreCase(email).ifPresentOrElse(user -> {
            if (user.getRole() != Role.ADMIN) {
                user.setRole(Role.ADMIN);
                users.save(user);
                log.info("Promoted existing user {} to ADMIN", email);
            }
        }, () -> {
            User admin = new User();
            admin.setEmail(email);
            String name = properties.username() == null || properties.username().isBlank()
                ? "admin" : properties.username().trim();
            admin.setUsername(name);
            admin.setPasswordHash(passwordEncoder.encode(properties.password()));
            admin.setRole(Role.ADMIN);
            users.save(admin);
            log.info("Created administrator account {}", email);
        });
    }
}
