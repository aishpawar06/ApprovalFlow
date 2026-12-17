package com.approvalflow.approvalflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.approvalflow.approvalflow.dto.AuthResponse;
import com.approvalflow.approvalflow.dto.LoginRequest;
import com.approvalflow.approvalflow.entity.User;
import com.approvalflow.approvalflow.entity.UserRole;
import com.approvalflow.approvalflow.repository.UserRepository;
import com.approvalflow.approvalflow.security.JwtService;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final long EXPIRATION_MILLIS = 900_000L;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, jwtService, EXPIRATION_MILLIS);
    }

    @Test
    void login_returnsBearerTokenForActiveUser() {
        User user = createUser(true);
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("correct-password", "hashed-password")).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("jwt-token");

        AuthResponse response = authService.login(
                new LoginRequest("  Alice@Example.COM  ", "correct-password"));

        verify(userRepository).findByEmail("alice@example.com");
        assertEquals("jwt-token", response.getAccessToken());
        assertEquals("Bearer", response.getTokenType());
        assertEquals(EXPIRATION_MILLIS, response.getExpiresInMillis());
    }

    @Test
    void login_rejectsIncorrectPassword() {
        User user = createUser(true);
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("incorrect-password", "hashed-password")).thenReturn(false);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.login(new LoginRequest("alice@example.com", "incorrect-password")));

        assertUnauthorizedWithGenericMessage(exception);
        verify(jwtService, never()).generateToken(user);
    }

    @Test
    void login_rejectsUnknownEmail() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.login(new LoginRequest("missing@example.com", "any-password")));

        assertUnauthorizedWithGenericMessage(exception);
        verifyNoInteractions(passwordEncoder, jwtService);
    }

    @Test
    void login_rejectsInactiveUser() {
        User user = createUser(false);
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("correct-password", "hashed-password")).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.login(new LoginRequest("alice@example.com", "correct-password")));

        assertUnauthorizedWithGenericMessage(exception);
        verify(jwtService, never()).generateToken(user);
    }

    private User createUser(boolean active) {
        User user = new User("Alice Smith", "alice@example.com", "hashed-password", UserRole.EMPLOYEE);
        user.setActive(active);
        return user;
    }

    private void assertUnauthorizedWithGenericMessage(ResponseStatusException exception) {
        assertEquals(HttpStatus.UNAUTHORIZED.value(), exception.getStatusCode().value());
        assertEquals("Invalid email or password", exception.getReason());
    }
}
