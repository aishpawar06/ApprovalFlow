package com.approvalflow.approvalflow.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.approvalflow.approvalflow.entity.User;
import com.approvalflow.approvalflow.entity.UserRole;
import com.approvalflow.approvalflow.service.UserService;
import jakarta.persistence.EntityNotFoundException;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(UserController.class)
@AutoConfigureMockMvc(addFilters = false)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @Test
    void getUserById_returnsUserResponseWithoutPasswordHash() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 12, 13, 13, 0, 0);
        User user = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE, now);
        when(userService.getUserById(1L)).thenReturn(user);

        mockMvc.perform(get("/api/users/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.fullName").value("Alice Smith"))
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.updatedAt").exists())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(content().string(not(containsString("secret-password-hash"))));
    }

    @Test
    void getUserByEmail_returnsUserResponseWithoutPasswordHash() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 12, 13, 13, 0, 0);
        User user = createUser(2L, "Bob Jones", "bob@example.com", UserRole.MANAGER, now);
        when(userService.getUserByEmail("bob@example.com")).thenReturn(user);

        mockMvc.perform(get("/api/users/email/bob@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(2))
                .andExpect(jsonPath("$.fullName").value("Bob Jones"))
                .andExpect(jsonPath("$.email").value("bob@example.com"))
                .andExpect(jsonPath("$.role").value("MANAGER"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(content().string(not(containsString("secret-password-hash"))));
    }

    @Test
    void getUserById_returns404JsonWhenNotFound() throws Exception {
        when(userService.getUserById(99L))
                .thenThrow(new EntityNotFoundException("User not found with id: 99"));

        mockMvc.perform(get("/api/users/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("User not found with id: 99"))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    void getUserByEmail_returns404JsonWhenNotFound() throws Exception {
        when(userService.getUserByEmail("missing@example.com"))
                .thenThrow(new EntityNotFoundException("User not found with email: missing@example.com"));

        mockMvc.perform(get("/api/users/email/missing@example.com"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("User not found with email: missing@example.com"))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    private User createUser(Long id, String fullName, String email, UserRole role, LocalDateTime timestamp) {
        User user = new User(fullName, email, "secret-password-hash", role);
        user.setId(id);
        user.setCreatedAt(timestamp);
        user.setUpdatedAt(timestamp);
        return user;
    }
}
