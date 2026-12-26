package com.approvalflow.approvalflow.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.approvalflow.approvalflow.dto.AssignmentDecisionRequest;
import com.approvalflow.approvalflow.dto.ManagerAssignmentResponse;
import com.approvalflow.approvalflow.entity.AssignmentStatus;
import com.approvalflow.approvalflow.entity.RequestStatus;
import com.approvalflow.approvalflow.exception.InvalidRequestStateException;
import com.approvalflow.approvalflow.security.SecurityConfig;
import com.approvalflow.approvalflow.service.FinanceAssignmentService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(FinanceAssignmentController.class)
@AutoConfigureMockMvc
@Import(SecurityConfig.class)
@TestPropertySource(properties =
        "app.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
class FinanceAssignmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FinanceAssignmentService financeAssignmentService;

    @Test
    void listAssignments_returns200ForFinanceUser() throws Exception {
        ManagerAssignmentResponse assignment = new ManagerAssignmentResponse(
                20L,
                10L,
                "Purchase laptop",
                "Need a replacement laptop",
                "Expense",
                "Alice Smith",
                "alice@example.com",
                RequestStatus.IN_REVIEW,
                2,
                "Finance Review",
                AssignmentStatus.PENDING,
                LocalDateTime.of(2026, 12, 13, 14, 0));

        when(financeAssignmentService.getMyAssignments("finance@example.com"))
                .thenReturn(List.of(assignment));

        mockMvc.perform(get("/api/finance/assignments").with(financeJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].assignmentId").value(20))
                .andExpect(jsonPath("$[0].stageNumber").value(2))
                .andExpect(jsonPath("$[0].stageName").value("Finance Review"));

        verify(financeAssignmentService).getMyAssignments("finance@example.com");
    }

    @Test
    void listAssignments_returnsEmptyListForFinanceUserWithNoAssignments() throws Exception {
        when(financeAssignmentService.getMyAssignments("finance@example.com"))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/finance/assignments").with(financeJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());

        verify(financeAssignmentService).getMyAssignments("finance@example.com");
    }

    @Test
    void managerCannotAccessFinanceAssignments() throws Exception {
        mockMvc.perform(get("/api/finance/assignments").with(managerJwt()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(financeAssignmentService);
    }

    @Test
    void employeeCannotAccessFinanceAssignments() throws Exception {
        mockMvc.perform(get("/api/finance/assignments").with(employeeJwt()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(financeAssignmentService);
    }

    @Test
    void unauthenticatedUserCannotAccessFinanceAssignments() throws Exception {
        mockMvc.perform(get("/api/finance/assignments"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(financeAssignmentService);
    }

    @Test
    void financeCanApproveAssignment() throws Exception {
        when(financeAssignmentService.reviewAssignment(
                eq(20L), eq("finance@example.com"), any(AssignmentDecisionRequest.class)))
                .thenReturn(decisionResponse(RequestStatus.APPROVED, AssignmentStatus.APPROVED));

        mockMvc.perform(patch("/api/finance/assignments/20/decision")
                        .with(financeJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "decision": "APPROVED",
                                    "comments": "Looks good."
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignmentStatus").value("APPROVED"))
                .andExpect(jsonPath("$.requestStatus").value("APPROVED"));

        verify(financeAssignmentService).reviewAssignment(
                eq(20L), eq("finance@example.com"), any(AssignmentDecisionRequest.class));
    }

    @Test
    void financeCanRejectAssignment() throws Exception {
        when(financeAssignmentService.reviewAssignment(
                eq(20L), eq("finance@example.com"), any(AssignmentDecisionRequest.class)))
                .thenReturn(decisionResponse(RequestStatus.REJECTED, AssignmentStatus.REJECTED));

        mockMvc.perform(patch("/api/finance/assignments/20/decision")
                        .with(financeJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "decision": "REJECTED",
                                    "comments": "Insufficient justification."
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignmentStatus").value("REJECTED"))
                .andExpect(jsonPath("$.requestStatus").value("REJECTED"));

        verify(financeAssignmentService).reviewAssignment(
                eq(20L), eq("finance@example.com"), any(AssignmentDecisionRequest.class));
    }

    @Test
    void financeDecisionRejectsChangesRequested() throws Exception {
        when(financeAssignmentService.reviewAssignment(
                eq(20L), eq("finance@example.com"), any(AssignmentDecisionRequest.class)))
                .thenThrow(new InvalidRequestStateException("Changes requested is unsupported"));

        mockMvc.perform(patch("/api/finance/assignments/20/decision")
                        .with(financeJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "decision": "CHANGES_REQUESTED",
                                    "comments": "Please update the details."
                                }
                                """))
                .andExpect(status().isConflict());

        verify(financeAssignmentService).reviewAssignment(
                eq(20L), eq("finance@example.com"), any(AssignmentDecisionRequest.class));
    }

    @Test
    void managerCannotReviewFinanceAssignment() throws Exception {
        mockMvc.perform(patch("/api/finance/assignments/20/decision")
                        .with(managerJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "decision": "APPROVED"
                                }
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(financeAssignmentService);
    }

    @Test
    void employeeCannotReviewFinanceAssignment() throws Exception {
        mockMvc.perform(patch("/api/finance/assignments/20/decision")
                        .with(employeeJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "decision": "APPROVED"
                                }
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(financeAssignmentService);
    }

    @Test
    void unauthenticatedUserCannotReviewFinanceAssignment() throws Exception {
        mockMvc.perform(patch("/api/finance/assignments/20/decision")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "decision": "APPROVED"
                                }
                                """))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(financeAssignmentService);
    }

    @Test
    void financeDecisionRequiresDecisionField() throws Exception {
        mockMvc.perform(patch("/api/finance/assignments/20/decision")
                        .with(financeJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "comments": "Some comments."
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(financeAssignmentService);
    }

    @Test
    void financeDecisionRejectsCommentsLongerThan1000Characters() throws Exception {
        String requestBody = "{\"decision\":\"APPROVED\",\"comments\":\""
                + "x".repeat(1001)
                + "\"}";

        mockMvc.perform(patch("/api/finance/assignments/20/decision")
                        .with(financeJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(financeAssignmentService);
    }

    private ManagerAssignmentResponse decisionResponse(
            RequestStatus requestStatus, AssignmentStatus assignmentStatus) {
        return new ManagerAssignmentResponse(
                20L,
                10L,
                "Purchase laptop",
                "Need a replacement laptop",
                "Expense",
                "Alice Smith",
                "alice@example.com",
                requestStatus,
                2,
                "Finance Review",
                assignmentStatus,
                LocalDateTime.of(2026, 12, 13, 14, 0));
    }

    private RequestPostProcessor financeJwt() {
        return jwt()
                .jwt(jwt -> jwt.subject("finance@example.com").claim("role", "FINANCE"))
                .authorities(new SimpleGrantedAuthority("ROLE_FINANCE"));
    }

    private RequestPostProcessor managerJwt() {
        return jwt()
                .jwt(jwt -> jwt.subject("manager@example.com").claim("role", "MANAGER"))
                .authorities(new SimpleGrantedAuthority("ROLE_MANAGER"));
    }

    private RequestPostProcessor employeeJwt() {
        return jwt()
                .jwt(jwt -> jwt.subject("employee@example.com").claim("role", "EMPLOYEE"))
                .authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"));
    }
}
