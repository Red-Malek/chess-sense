package com.chesssense.backend.service;

import com.chesssense.backend.entity.User;
import com.chesssense.backend.exception.UnauthorizedException;
import com.chesssense.backend.repository.UserRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The user behind the current request, taken from the validated JWT in the security context
 * (its subject is the user id). Never from ids sent by the client.
 */
@Component
public class CurrentUserProvider {

    private final UserRepository users;

    public CurrentUserProvider(UserRepository users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public User current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            throw new UnauthorizedException("Authentication required");
        }
        long id;
        try {
            id = Long.parseLong(auth.getName());
        } catch (NumberFormatException e) {
            throw new UnauthorizedException("Invalid token subject");
        }
        return users.findById(id).orElseThrow(() -> new UnauthorizedException("This account no longer exists"));
    }
}
