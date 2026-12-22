package com.approvalflow.approvalflow.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.approvalflow.approvalflow.dto.ManagerAssignmentResponse;
import com.approvalflow.approvalflow.entity.AssignmentStatus;
import com.approvalflow.approvalflow.entity.RequestStatus;
import com.approvalflow.approvalflow.security.SecurityConfig;
import com.approvalflow.approvalflow.service.ManagerAssignmentService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(ManagerAssignmentController.class)
@AutoConfigureMockMvc
@Import(SecurityConfig.class)
@TestPropertySource(properties =
        "app.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
class ManagerAssignmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ManagerAssignmentService managerAssignmentService;

    @Test
    void listAssignments_returns200ForManager() throws Exception {
        ManagerAssignmentResponse assignment = new ManagerAssignmentResponse(
                20L,
                10L,
                "Purchase laptop",
                "Need a replacement laptop",
                "Expense",
                "Alice Smith",
                "alice@example.com",
                RequestStatus.IN_REVIEW,
                1,
                "Manager Review",
                AssignmentStatus.PENDING,
                LocalDateTime.of(2026, 12, 13, 14, 0, 0));
        when(managerAssignmentService.getMyAssignments("manager@example.com"))
                .thenReturn(List.of(assignment));

        mockMvc.perform(get("/api/manager/assignments").with(managerJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].assignmentId").value(20))
                .andExpect(jsonPath("$[0].requestTitle").value("Purchase laptop"))
                .andExpect(jsonPath("$[0].employeeName").value("Alice Smith"))
                .andExpect(jsonPath("$[0].assignmentStatus").value("PENDING"))
                .andExpect(jsonPath("$[0].stageNumber").value(1));

        verify(managerAssignmentService).getMyAssignments("manager@example.com");
    }

    @Test
    void listAssignments_returnsEmptyListForManagerWithNoAssignments() throws Exception {
        when(managerAssignmentService.getMyAssignments("manager@example.com"))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/manager/assignments").with(managerJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());

        verify(managerAssignmentService).getMyAssignments("manager@example.com");
    }

    @Test
    void employeeCannotAccessManagerAssignments() throws Exception {
        mockMvc.perform(get("/api/manager/assignments").with(employeeJwt()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(managerAssignmentService);
    }

    @Test
    void unauthenticatedUserCannotAccessManagerAssignments() throws Exception {
        mockMvc.perform(get("/api/manager/assignments"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(managerAssignmentService);
    }

    private RequestPostProcessor managerJwt() {
        return jwt()
                .jwt(jwt -> jwt.subject("manager@example.com").claim("role", "MANAGER"))
                .authorities(new SimpleGrantedAuthority("ROLE_MANAGER"));
    }

    private RequestPostProcessor employeeJwt() {
        return jwt()
                .jwt(jwt -> jwt.subject("alice@example.com").claim("role", "EMPLOYEE"))
                .authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"));
    }
}
