package com.chesssense.backend.service;

import com.chesssense.backend.entity.Role;
import com.chesssense.backend.entity.User;
import com.chesssense.backend.repository.UserRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * TEMPORARY (M3): returns a fixed development player, created on first use.
 * It has no usable password. Replace with the authenticated user in M5 (task 5.x).
 */
@Component
public class CurrentUserProvider {

    static final String DEV_EMAIL = "dev-player@chesssense.local";

    private final UserRepository users;

    public CurrentUserProvider(UserRepository users) {
        this.users = users;
    }

    @Transactional
    public User current() {
        return users.findByEmailIgnoreCase(DEV_EMAIL).orElseGet(() -> {
            User user = new User();
            user.setUsername("dev-player");
            user.setEmail(DEV_EMAIL);
            user.setPasswordHash("!disabled");
            user.setRole(Role.PLAYER);
            return users.save(user);
        });
    }
}
