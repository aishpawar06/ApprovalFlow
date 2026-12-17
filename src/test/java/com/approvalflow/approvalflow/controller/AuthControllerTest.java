package com.approvalflow.approvalflow.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.approvalflow.approvalflow.dto.AuthResponse;
import com.approvalflow.approvalflow.dto.LoginRequest;
import com.approvalflow.approvalflow.dto.UserRegistrationRequest;
import com.approvalflow.approvalflow.dto.UserResponse;
import com.approvalflow.approvalflow.entity.UserRole;
import com.approvalflow.approvalflow.exception.DuplicateEmailException;
import com.approvalflow.approvalflow.service.AuthService;
import com.approvalflow.approvalflow.service.UserService;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private AuthService authService;

    @Test
    void login_returns200AndTokenResponseWithoutPassword() throws Exception {
        LoginRequest request = new LoginRequest("alice@example.com", "StrongPass123");
        AuthResponse response = new AuthResponse("jwt-token", 900_000L);
        when(authService.login(any(LoginRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("jwt-token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresInMillis").value(900_000))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(content().string(not(containsString("StrongPass123"))));
    }

    @Test
    void login_returns400WhenEmailIsInvalid() throws Exception {
        LoginRequest request = new LoginRequest("not-an-email", "StrongPass123");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists());

        verify(authService, never()).login(any(LoginRequest.class));
    }

    @Test
    void login_returns401ForInvalidCredentials() throws Exception {
        LoginRequest request = new LoginRequest("alice@example.com", "incorrect-password");
        when(authService.login(any(LoginRequest.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(not(containsString("alice@example.com"))))
                .andExpect(content().string(not(containsString("incorrect-password"))));
    }

    @Test
    void register_returns201AndSafeUserResponse() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 12, 13, 14, 0, 0);
        UserRegistrationRequest request = new UserRegistrationRequest(
                "Alice Smith",
                "alice@example.com",
                "StrongPass123"
        );
        UserResponse response = new UserResponse(
                1L,
                "Alice Smith",
                "alice@example.com",
                UserRole.EMPLOYEE,
                true,
                now,
                now
        );
        when(userService.registerUser(any(UserRegistrationRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.fullName").value("Alice Smith"))
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.updatedAt").exists())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(content().string(not(containsString("StrongPass123"))));
    }

    @Test
    void register_returns400WhenEmailIsInvalid() throws Exception {
        UserRegistrationRequest request = new UserRegistrationRequest(
                "Alice Smith",
                "not-an-email",
                "StrongPass123"
        );

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.trace").doesNotExist());

        verify(userService, never()).registerUser(any(UserRegistrationRequest.class));
    }

    @Test
    void register_returns400WhenFullNameIsBlank() throws Exception {
        UserRegistrationRequest request = new UserRegistrationRequest(
                "   ",
                "alice@example.com",
                "StrongPass123"
        );

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.fullName").exists());

        verify(userService, never()).registerUser(any(UserRegistrationRequest.class));
    }

    @Test
    void register_returns400WhenPasswordIsTooShort() throws Exception {
        UserRegistrationRequest request = new UserRegistrationRequest(
                "Alice Smith",
                "alice@example.com",
                "short"
        );

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.password").exists());

        verify(userService, never()).registerUser(any(UserRegistrationRequest.class));
    }

    @Test
    void register_returns409WhenEmailAlreadyExists() throws Exception {
        UserRegistrationRequest request = new UserRegistrationRequest(
                "Alice Smith",
                "alice@example.com",
                "StrongPass123"
        );
        when(userService.registerUser(any(UserRegistrationRequest.class)))
                .thenThrow(new DuplicateEmailException("An account with email 'alice@example.com' already exists."));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("An account with email 'alice@example.com' already exists."))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.trace").doesNotExist());
    }
}
