package com.approvalflow.approvalflow.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.approvalflow.approvalflow.dto.CreateApprovalRequest;
import com.approvalflow.approvalflow.dto.AuditLogResponse;
import com.approvalflow.approvalflow.dto.ResubmitApprovalRequest;
import com.approvalflow.approvalflow.entity.ApprovalRequest;
import com.approvalflow.approvalflow.entity.AuditAction;
import com.approvalflow.approvalflow.entity.RequestStatus;
import com.approvalflow.approvalflow.entity.User;
import com.approvalflow.approvalflow.entity.UserRole;
import com.approvalflow.approvalflow.exception.InvalidRequestStateException;
import com.approvalflow.approvalflow.security.SecurityConfig;
import com.approvalflow.approvalflow.service.ApprovalRequestService;
import com.approvalflow.approvalflow.service.AuditLogService;
import com.approvalflow.approvalflow.service.UserService;
import jakarta.persistence.EntityNotFoundException;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.ObjectMapper;

@WebMvcTest(ApprovalRequestController.class)
@AutoConfigureMockMvc
@Import(SecurityConfig.class)
@TestPropertySource(properties =
        "app.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
class ApprovalRequestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ApprovalRequestService approvalRequestService;

    @MockitoBean
    private AuditLogService auditLogService;

    @MockitoBean
    private UserService userService;

    @Test
    void createRequest_returns201ForEmployee() throws Exception {
        User employee = createUser(1L);
        ApprovalRequest request = createRequest(10L, employee, RequestStatus.DRAFT);
        CreateApprovalRequest body = new CreateApprovalRequest(
                "Purchase laptop",
                "Need a replacement laptop",
                "Expense");
        when(userService.getUserByEmail("alice@example.com")).thenReturn(employee);
        when(approvalRequestService.createRequest(
                "Purchase laptop",
                "Need a replacement laptop",
                "Expense",
                1L)).thenReturn(request);

        mockMvc.perform(post("/api/requests")
                        .with(employeeJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.title").value("Purchase laptop"))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.submittedById").value(1))
                .andExpect(jsonPath("$.submittedBy").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        verify(userService).getUserByEmail("alice@example.com");
    }

    @Test
    void listRequests_returns200ForEmployee() throws Exception {
        User employee = createUser(1L);
        ApprovalRequest request = createRequest(10L, employee, RequestStatus.SUBMITTED);
        when(userService.getUserByEmail("alice@example.com")).thenReturn(employee);
        when(approvalRequestService.getMyRequests(1L)).thenReturn(List.of(request));

        mockMvc.perform(get("/api/requests").with(employeeJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].submittedById").value(1));
    }

    @Test
    void listRequests_returnsEmptyListWhenEmployeeHasNoRequests() throws Exception {
        User employee = createUser(1L);
        when(userService.getUserByEmail("alice@example.com")).thenReturn(employee);
        when(approvalRequestService.getMyRequests(1L)).thenReturn(List.of());

        mockMvc.perform(get("/api/requests").with(employeeJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void getRequestById_returns200ForOwner() throws Exception {
        User employee = createUser(1L);
        ApprovalRequest request = createRequest(10L, employee, RequestStatus.IN_REVIEW);
        when(userService.getUserByEmail("alice@example.com")).thenReturn(employee);
        when(approvalRequestService.getMyRequestById(10L, 1L)).thenReturn(request);

        mockMvc.perform(get("/api/requests/10").with(employeeJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.status").value("IN_REVIEW"))
                .andExpect(jsonPath("$.submittedById").value(1));
    }

    @Test
    void submitRequest_returns200AndUsesAuthenticatedEmployeeId() throws Exception {
        User employee = createUser(1L);
        ApprovalRequest request = createRequest(10L, employee, RequestStatus.SUBMITTED);
        when(userService.getUserByEmail("alice@example.com")).thenReturn(employee);
        when(approvalRequestService.submitMyRequest(10L, 1L)).thenReturn(request);

        mockMvc.perform(post("/api/requests/10/submit")
                        .with(employeeJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"employeeId\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.submittedById").value(1));

        verify(userService).getUserByEmail("alice@example.com");
        verify(approvalRequestService).submitMyRequest(10L, 1L);
    }

    @Test
    void submitRequest_returns404WhenRequestIsMissing() throws Exception {
        User employee = createUser(1L);
        when(userService.getUserByEmail("alice@example.com")).thenReturn(employee);
        when(approvalRequestService.submitMyRequest(99L, 1L))
                .thenThrow(new EntityNotFoundException(
                        "Approval request not found with id: 99"));

        mockMvc.perform(post("/api/requests/99/submit").with(employeeJwt()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void submitRequest_returns403WhenRequestBelongsToAnotherEmployee() throws Exception {
        User employee = createUser(1L);
        when(userService.getUserByEmail("alice@example.com")).thenReturn(employee);
        when(approvalRequestService.submitMyRequest(10L, 1L))
                .thenThrow(new AccessDeniedException(
                        "You do not have access to this approval request"));

        mockMvc.perform(post("/api/requests/10/submit").with(employeeJwt()))
                .andExpect(status().isForbidden());
    }

    @Test
    void submitRequest_returns409WhenRequestIsNotDraft() throws Exception {
        User employee = createUser(1L);
        when(userService.getUserByEmail("alice@example.com")).thenReturn(employee);
        when(approvalRequestService.submitMyRequest(10L, 1L))
                .thenThrow(new InvalidRequestStateException(
                        "Only DRAFT approval requests can be submitted"));
        when(approvalRequestService.submitMyRequest(11L, 1L))
                .thenThrow(new InvalidRequestStateException(
                        "Only DRAFT approval requests can be submitted"));

        mockMvc.perform(post("/api/requests/10/submit").with(employeeJwt()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
        mockMvc.perform(post("/api/requests/11/submit").with(employeeJwt()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void resubmitRequest_returns200AndUsesAuthenticatedEmployeeIdentity() throws Exception {
        User employee = createUser(1L);
        ApprovalRequest request = createRequest(10L, employee, RequestStatus.SUBMITTED);
        ResubmitApprovalRequest body = new ResubmitApprovalRequest(
                "Updated request",
                "Updated details",
                "Equipment");
        when(userService.getUserByEmail("alice@example.com")).thenReturn(employee);
        when(approvalRequestService.resubmitMyRequest(
                10L,
                1L,
                "Updated request",
                "Updated details",
                "Equipment")).thenReturn(request);

        mockMvc.perform(put("/api/requests/10/resubmit")
                        .with(employeeJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.submittedById").value(1));

        verify(userService).getUserByEmail("alice@example.com");
        verify(approvalRequestService).resubmitMyRequest(
                10L,
                1L,
                "Updated request",
                "Updated details",
                "Equipment");
    }

    @Test
    void resubmitRequest_returns400AndDoesNotCallServiceForInvalidBody() throws Exception {
        ResubmitApprovalRequest body = new ResubmitApprovalRequest(" ", "", " ");

        mockMvc.perform(put("/api/requests/10/resubmit")
                        .with(employeeJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.title").exists())
                .andExpect(jsonPath("$.fieldErrors.description").exists())
                .andExpect(jsonPath("$.fieldErrors.requestType").exists());

        verify(approvalRequestService, never()).resubmitMyRequest(
                any(), any(), any(), any(), any());
        verify(userService, never()).getUserByEmail(any());
    }

    @Test
    void auditHistory_employeeCanReadOwnRequestHistory() throws Exception {
        when(auditLogService.getRequestAuditHistory(10L, "alice@example.com"))
                .thenReturn(List.of(auditEntry(
                        1L,
                        AuditAction.REQUEST_CREATED,
                        null,
                        RequestStatus.DRAFT,
                        LocalDateTime.of(2026, 12, 1, 10, 0))));

        mockMvc.perform(get("/api/requests/10/audit-logs").with(employeeJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].action").value("REQUEST_CREATED"))
                .andExpect(jsonPath("$[0].actorId").value(1))
                .andExpect(jsonPath("$[0].approvalRequestId").value(10))
                .andExpect(jsonPath("$[0].previousStatus").doesNotExist())
                .andExpect(jsonPath("$[0].newStatus").value("DRAFT"));

        verify(auditLogService).getRequestAuditHistory(10L, "alice@example.com");
    }

    @Test
    void auditHistory_employeeCannotReadAnotherEmployeesRequestHistory() throws Exception {
        when(auditLogService.getRequestAuditHistory(10L, "alice@example.com"))
                .thenThrow(new AccessDeniedException("Not the request owner"));

        mockMvc.perform(get("/api/requests/10/audit-logs").with(employeeJwt()))
                .andExpect(status().isForbidden());

        verify(auditLogService).getRequestAuditHistory(10L, "alice@example.com");
    }

    @Test
    void auditHistory_managerCanReadAssignedRequestHistory() throws Exception {
        when(auditLogService.getRequestAuditHistory(10L, "manager@example.com"))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/requests/10/audit-logs").with(managerJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        verify(auditLogService).getRequestAuditHistory(10L, "manager@example.com");
    }

    @Test
    void auditHistory_managerCannotReadUnassignedRequestHistory() throws Exception {
        when(auditLogService.getRequestAuditHistory(10L, "manager@example.com"))
                .thenThrow(new AccessDeniedException("Not assigned to request"));

        mockMvc.perform(get("/api/requests/10/audit-logs").with(managerJwt()))
                .andExpect(status().isForbidden());

        verify(auditLogService).getRequestAuditHistory(10L, "manager@example.com");
    }

    @Test
    void auditHistory_adminCanReadAnyRequestHistory() throws Exception {
        when(auditLogService.getRequestAuditHistory(10L, "admin@example.com"))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/requests/10/audit-logs").with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        verify(auditLogService).getRequestAuditHistory(10L, "admin@example.com");
    }

    @Test
    void auditHistory_financeCanReachAuditHistory() throws Exception {
        when(auditLogService.getRequestAuditHistory(10L, "finance@example.com"))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/requests/10/audit-logs").with(financeJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        verify(auditLogService).getRequestAuditHistory(10L, "finance@example.com");
    }

    @Test
    void auditHistory_returnsRecordsChronologically() throws Exception {
        when(auditLogService.getRequestAuditHistory(10L, "alice@example.com"))
                .thenReturn(List.of(
                        auditEntry(
                                1L,
                                AuditAction.REQUEST_CREATED,
                                null,
                                RequestStatus.DRAFT,
                                LocalDateTime.of(2026, 12, 1, 10, 0)),
                        auditEntry(
                                1L,
                                AuditAction.REQUEST_SUBMITTED,
                                RequestStatus.DRAFT,
                                RequestStatus.SUBMITTED,
                                LocalDateTime.of(2026, 12, 1, 10, 1))));

        mockMvc.perform(get("/api/requests/10/audit-logs").with(employeeJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].action").value("REQUEST_CREATED"))
                .andExpect(jsonPath("$[1].action").value("REQUEST_SUBMITTED"));
    }

    @Test
    void statusFilter_returnsFilteredRequests() throws Exception {
        User employee = createUser(1L);
        ApprovalRequest request = createRequest(10L, employee, RequestStatus.APPROVED);
        when(userService.getUserByEmail("alice@example.com")).thenReturn(employee);
        when(approvalRequestService.getMyRequestsByStatus(1L, RequestStatus.APPROVED))
                .thenReturn(List.of(request));

        mockMvc.perform(get("/api/requests")
                        .param("status", "APPROVED")
                        .with(employeeJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("APPROVED"));
    }

    @Test
    void invalidStatus_returns400() throws Exception {
        mockMvc.perform(get("/api/requests")
                        .param("status", "INVALID")
                        .with(employeeJwt()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verify(userService, never()).getUserByEmail(any());
    }

    @Test
    void invalidCreateRequest_returns400() throws Exception {
        CreateApprovalRequest body = new CreateApprovalRequest(
                " ",
                " ",
                " ");

        mockMvc.perform(post("/api/requests")
                        .with(employeeJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.title").exists())
                .andExpect(jsonPath("$.fieldErrors.description").exists())
                .andExpect(jsonPath("$.fieldErrors.requestType").exists());

        verify(approvalRequestService, never()).createRequest(
                any(),
                any(),
                any(),
                any());
    }

    @Test
    void missingRequest_returns404() throws Exception {
        User employee = createUser(1L);
        when(userService.getUserByEmail("alice@example.com")).thenReturn(employee);
        when(approvalRequestService.getMyRequestById(99L, 1L))
                .thenThrow(new EntityNotFoundException("Approval request not found with id: 99"));

        mockMvc.perform(get("/api/requests/99").with(employeeJwt()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Approval request not found with id: 99"));
    }

    @Test
    void employeeCannotAccessRequestOwnedByAnotherEmployee() throws Exception {
        User employee = createUser(1L);
        when(userService.getUserByEmail("alice@example.com")).thenReturn(employee);
        when(approvalRequestService.getMyRequestById(10L, 1L))
                .thenThrow(new AccessDeniedException("You do not have access to this approval request"));

        mockMvc.perform(get("/api/requests/10").with(employeeJwt()))
                .andExpect(status().isForbidden());
    }

    @Test
    void nonEmployeeCannotAccessRequests() throws Exception {
        RequestPostProcessor adminJwt = jwt()
                .jwt(jwt -> jwt.subject("admin@example.com").claim("role", "ADMIN"))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
        CreateApprovalRequest validBody = new CreateApprovalRequest(
                "Admin request",
                "Admin request description",
                "Administrative");

        mockMvc.perform(post("/api/requests")
                        .with(adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validBody)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/requests").with(adminJwt))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/requests/10").with(adminJwt))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/requests/10/submit").with(adminJwt))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/requests/10/resubmit")
                        .with(adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ResubmitApprovalRequest(
                                "Title", "Description", "Expense"))))
                .andExpect(status().isForbidden());

        verify(approvalRequestService, never()).resubmitMyRequest(
                any(), any(), any(), any(), any());
    }

    @Test
    void unauthenticatedRequests_return401() throws Exception {
        mockMvc.perform(post("/api/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/requests"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/requests/10"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/requests/10/submit"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/requests/10/resubmit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Title\",\"description\":\"Description\","
                                + "\"requestType\":\"Expense\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/requests/10/audit-logs"))
                .andExpect(status().isUnauthorized());
    }

    private RequestPostProcessor employeeJwt() {
        return jwt()
                .jwt(jwt -> jwt.subject("alice@example.com").claim("role", "EMPLOYEE"))
                .authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"));
    }

    private RequestPostProcessor managerJwt() {
        return jwt()
                .jwt(jwt -> jwt.subject("manager@example.com").claim("role", "MANAGER"))
                .authorities(new SimpleGrantedAuthority("ROLE_MANAGER"));
    }

    private RequestPostProcessor adminJwt() {
        return jwt()
                .jwt(jwt -> jwt.subject("admin@example.com").claim("role", "ADMIN"))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private RequestPostProcessor financeJwt() {
        return jwt()
                .jwt(jwt -> jwt.subject("finance@example.com").claim("role", "FINANCE"))
                .authorities(new SimpleGrantedAuthority("ROLE_FINANCE"));
    }

    private AuditLogResponse auditEntry(
            Long actorId,
            AuditAction action,
            RequestStatus previousStatus,
            RequestStatus newStatus,
            LocalDateTime createdAt) {
        return new AuditLogResponse(
                null,
                actorId,
                action,
                10L,
                previousStatus,
                newStatus,
                createdAt);
    }

    private User createUser(Long id) {
        LocalDateTime now = LocalDateTime.of(2026, 12, 13, 14, 0, 0);
        User user = new User(
                "Alice Smith",
                "alice@example.com",
                "hashed-password",
                UserRole.EMPLOYEE);
        user.setId(id);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        return user;
    }

    private ApprovalRequest createRequest(
            Long id,
            User employee,
            RequestStatus status) {
        ApprovalRequest request = new ApprovalRequest(
                "Purchase laptop",
                "Need a replacement laptop",
                "Expense",
                employee);
        request.setId(id);
        request.setStatus(status);
        request.setCreatedAt(LocalDateTime.of(2026, 12, 13, 14, 0, 0));
        request.setUpdatedAt(LocalDateTime.of(2026, 12, 13, 14, 0, 0));
        return request;
    }
}
