package com.approvalflow.approvalflow.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.approvalflow.approvalflow.entity.User;
import com.approvalflow.approvalflow.entity.UserRole;
import com.approvalflow.approvalflow.exception.InvalidFinanceAssignmentException;
import com.approvalflow.approvalflow.exception.InvalidManagerAssignmentException;
import com.approvalflow.approvalflow.security.SecurityConfig;
import com.approvalflow.approvalflow.service.UserService;
import jakarta.persistence.EntityNotFoundException;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(UserController.class)
@AutoConfigureMockMvc
@Import(SecurityConfig.class)
@TestPropertySource(properties =
        "app.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @Test
    @WithMockUser(roles = "ADMIN")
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
    @WithMockUser(roles = "ADMIN")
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
    @WithMockUser(roles = "ADMIN")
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
    @WithMockUser(roles = "ADMIN")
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

    @Test
    @WithMockUser(roles = "ADMIN")
    void assignManager_returnsUpdatedEmployeeWithoutSensitiveFields() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 12, 13, 13, 0, 0);
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE, now);
        User manager = createUser(2L, "Bob Jones", "bob@example.com", UserRole.MANAGER, now);
        employee.setManager(manager);
        when(userService.assignManager(1L, 2L)).thenReturn(employee);

        mockMvc.perform(put("/api/users/1/manager")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"managerId\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.fullName").value("Alice Smith"))
                .andExpect(jsonPath("$.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.manager").doesNotExist())
                .andExpect(content().string(not(containsString("secret-password-hash"))));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void assignManager_returns404WhenEmployeeIsMissing() throws Exception {
        when(userService.assignManager(99L, 2L))
                .thenThrow(new EntityNotFoundException("Employee not found with id: 99"));

        mockMvc.perform(put("/api/users/99/manager")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"managerId\":2}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Employee not found with id: 99"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void assignManager_returns404WhenManagerIsMissing() throws Exception {
        when(userService.assignManager(1L, 99L))
                .thenThrow(new EntityNotFoundException("Manager not found with id: 99"));

        mockMvc.perform(put("/api/users/1/manager")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"managerId\":99}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Manager not found with id: 99"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void assignManager_returns400ForInvalidAssignment() throws Exception {
        when(userService.assignManager(1L, 1L))
                .thenThrow(new InvalidManagerAssignmentException(
                        "A user cannot be assigned as their own manager"));

        mockMvc.perform(put("/api/users/1/manager")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"managerId\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message")
                        .value("A user cannot be assigned as their own manager"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void assignManager_returns400WhenManagerIdIsMissingOrInvalid() throws Exception {
        mockMvc.perform(put("/api/users/1/manager")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.managerId").exists());

        mockMvc.perform(put("/api/users/1/manager")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"managerId\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.managerId").exists());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void assignFinanceReviewer_returnsUpdatedEmployeeWithSafeFinanceReviewerId() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 12, 13, 13, 0, 0);
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE, now);
        User manager = createUser(2L, "Bob Jones", "bob@example.com", UserRole.MANAGER, now);
        User financeReviewer = createUser(
                3L, "Casey Finance", "casey@example.com", UserRole.FINANCE, now);
        employee.setManager(manager);
        employee.setFinanceReviewer(financeReviewer);
        when(userService.assignFinanceReviewer(1L, 3L)).thenReturn(employee);

        mockMvc.perform(put("/api/users/1/finance-reviewer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"financeReviewerId\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$.financeReviewerId").value(3))
                .andExpect(jsonPath("$.financeReviewer").doesNotExist())
                .andExpect(jsonPath("$.manager").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(content().string(not(containsString("secret-password-hash"))))
                .andExpect(content().string(not(containsString("casey@example.com"))));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void assignFinanceReviewer_returns404WhenEmployeeIsMissing() throws Exception {
        when(userService.assignFinanceReviewer(99L, 3L))
                .thenThrow(new EntityNotFoundException("Employee not found with id: 99"));

        mockMvc.perform(put("/api/users/99/finance-reviewer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"financeReviewerId\":3}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Employee not found with id: 99"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void assignFinanceReviewer_returns404WhenFinanceReviewerIsMissing() throws Exception {
        when(userService.assignFinanceReviewer(1L, 99L))
                .thenThrow(new EntityNotFoundException("Finance reviewer not found with id: 99"));

        mockMvc.perform(put("/api/users/1/finance-reviewer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"financeReviewerId\":99}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message")
                        .value("Finance reviewer not found with id: 99"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void assignFinanceReviewer_returns400ForInvalidAssignment() throws Exception {
        when(userService.assignFinanceReviewer(1L, 1L))
                .thenThrow(new InvalidFinanceAssignmentException(
                        "A user cannot be assigned as their own Finance reviewer"));

        mockMvc.perform(put("/api/users/1/finance-reviewer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"financeReviewerId\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message")
                        .value("A user cannot be assigned as their own Finance reviewer"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void assignFinanceReviewer_requiresPositiveReviewerId() throws Exception {
        mockMvc.perform(put("/api/users/1/finance-reviewer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.financeReviewerId").exists());

        mockMvc.perform(put("/api/users/1/finance-reviewer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"financeReviewerId\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.financeReviewerId").exists());
    }

    @Test
    @WithMockUser(roles = "EMPLOYEE")
    void employee_cannotAccessEitherEndpoint() throws Exception {
        mockMvc.perform(get("/api/users/1"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/users/email/alice@example.com"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/users/1/manager")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"managerId\":2}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/users/1/finance-reviewer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"financeReviewerId\":3}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void manager_cannotAccessEitherEndpoint() throws Exception {
        mockMvc.perform(get("/api/users/1"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/users/email/alice@example.com"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/users/1/manager")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"managerId\":2}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/users/1/finance-reviewer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"financeReviewerId\":3}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "FINANCE")
    void finance_cannotAccessEitherEndpoint() throws Exception {
        mockMvc.perform(get("/api/users/1"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/users/email/alice@example.com"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/users/1/manager")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"managerId\":2}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/users/1/finance-reviewer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"financeReviewerId\":3}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void unauthenticatedRequests_return401() throws Exception {
        mockMvc.perform(get("/api/users/1"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/users/email/alice@example.com"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/users/1/manager")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"managerId\":2}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/users/1/finance-reviewer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"financeReviewerId\":3}"))
                .andExpect(status().isUnauthorized());
    }

    private User createUser(Long id, String fullName, String email, UserRole role, LocalDateTime timestamp) {
        User user = new User(fullName, email, "secret-password-hash", role);
        user.setId(id);
        user.setCreatedAt(timestamp);
        user.setUpdatedAt(timestamp);
        return user;
    }
}
