package com.chesssense.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.chesssense.backend.entity.User;
import com.chesssense.backend.exception.UnauthorizedException;
import com.chesssense.backend.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

class CurrentUserProviderTest {

    private UserRepository users;
    private CurrentUserProvider provider;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        provider = new CurrentUserProvider(users);
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static void authenticateAs(String name) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
            name, null, List.of(new SimpleGrantedAuthority("ROLE_PLAYER"))));
    }

    @Test
    void returnsTheUserNamedByTheTokenSubject() {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", 42L);
        when(users.findById(42L)).thenReturn(Optional.of(user));
        authenticateAs("42");

        assertThat(provider.current()).isSameAs(user);
    }

    @Test
    void noAuthenticationIsUnauthorized() {
        assertThatThrownBy(provider::current).isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void anonymousAuthenticationIsUnauthorized() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
            "key", "anonymous", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));
        assertThatThrownBy(provider::current).isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void unknownOrMalformedSubjectIsUnauthorized() {
        authenticateAs("7");
        when(users.findById(7L)).thenReturn(Optional.empty());
        assertThatThrownBy(provider::current).isInstanceOf(UnauthorizedException.class);

        authenticateAs("not-a-number");
        assertThatThrownBy(provider::current).isInstanceOf(UnauthorizedException.class);
    }
}
