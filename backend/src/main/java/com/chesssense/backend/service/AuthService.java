package com.chesssense.backend.service;

import com.chesssense.backend.dto.AuthResponse;
import com.chesssense.backend.dto.ChangePasswordRequest;
import com.chesssense.backend.dto.LoginRequest;
import com.chesssense.backend.dto.RegisterRequest;
import com.chesssense.backend.dto.UpdateProfileRequest;
import com.chesssense.backend.dto.UserResponse;
import com.chesssense.backend.entity.Role;
import com.chesssense.backend.entity.User;
import com.chesssense.backend.exception.BadRequestException;
import com.chesssense.backend.exception.ConflictException;
import com.chesssense.backend.exception.UnauthorizedException;
import com.chesssense.backend.mapper.UserMapper;
import com.chesssense.backend.repository.UserRepository;
import com.chesssense.backend.security.TokenService;
import java.util.Locale;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AuthService {

    private static final String BAD_CREDENTIALS = "Invalid email or password";

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokens;
    private final CurrentUserProvider currentUser;
    /** Compared against when the email is unknown, so both failures take about as long. */
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, TokenService tokens,
                       CurrentUserProvider currentUser) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.currentUser = currentUser;
        this.dummyHash = passwordEncoder.encode("timing-equalisation-only");
    }

    /** New accounts are always players; administrators come from configuration. */
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String username = request.username().trim();
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account with this email already exists");
        }
        if (users.existsByUsernameIgnoreCase(username)) {
            throw new ConflictException("This username is already taken");
        }
        User user = new User();
        user.setEmail(email);
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.PLAYER);
        return authenticated(users.saveAndFlush(user));
    }

    public AuthResponse login(LoginRequest request) {
        Optional<User> user = users.findByEmailIgnoreCase(request.email().trim());
        String hash = user.map(User::getPasswordHash).orElse(dummyHash);
        boolean matches = passwordEncoder.matches(request.password(), hash);
        if (user.isEmpty() || !matches) {
            throw new UnauthorizedException(BAD_CREDENTIALS);
        }
        return authenticated(user.get());
    }

    public UserResponse me() {
        return UserMapper.toResponse(currentUser.current());
    }

    @Transactional
    public UserResponse updateProfile(UpdateProfileRequest request) {
        User user = currentUser.current();
        String username = request.username().trim();
        if (users.existsByUsernameIgnoreCaseAndIdNot(username, user.getId())) {
            throw new ConflictException("This username is already taken");
        }
        user.setUsername(username);
        return UserMapper.toResponse(users.save(user));
    }

    @Transactional
    public void changePassword(ChangePasswordRequest request) {
        User user = currentUser.current();
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("The current password is not correct");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        users.save(user);
    }

    private AuthResponse authenticated(User user) {
        TokenService.IssuedToken token = tokens.issue(user);
        return new AuthResponse(token.value(), "Bearer", token.expiresAt(), UserMapper.toResponse(user));
    }
}
