package com.approvalflow.approvalflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.approvalflow.approvalflow.dto.AuditLogResponse;
import com.approvalflow.approvalflow.entity.ApprovalAssignment;
import com.approvalflow.approvalflow.entity.ApprovalRequest;
import com.approvalflow.approvalflow.entity.AssignmentStatus;
import com.approvalflow.approvalflow.entity.AuditAction;
import com.approvalflow.approvalflow.entity.AuditLog;
import com.approvalflow.approvalflow.entity.RequestStatus;
import com.approvalflow.approvalflow.entity.User;
import com.approvalflow.approvalflow.entity.UserRole;
import com.approvalflow.approvalflow.repository.ApprovalAssignmentRepository;
import com.approvalflow.approvalflow.repository.ApprovalRequestRepository;
import com.approvalflow.approvalflow.repository.AuditLogRepository;
import com.approvalflow.approvalflow.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class AuditLogServiceTest {

    @Mock
    private AuditLogRepository auditLogRepository;

    @Mock
    private ApprovalRequestRepository approvalRequestRepository;

    @Mock
    private ApprovalAssignmentRepository approvalAssignmentRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private AuditLogService auditLogService;

    @Test
    void record_persistsActorRequestActionAndStatusTransition() {
        User actor = createUser(1L, "alice@example.com", UserRole.EMPLOYEE);
        ApprovalRequest request = createRequest(10L, actor);

        auditLogService.record(
                actor,
                request,
                AuditAction.REQUEST_SUBMITTED,
                RequestStatus.DRAFT,
                RequestStatus.SUBMITTED);

        ArgumentCaptor<AuditLog> auditLogCaptor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(auditLogCaptor.capture());
        AuditLog saved = auditLogCaptor.getValue();
        assertEquals(actor, saved.getActor());
        assertEquals(request, saved.getApprovalRequest());
        assertEquals(AuditAction.REQUEST_SUBMITTED, saved.getAction());
        assertEquals(RequestStatus.DRAFT, saved.getPreviousStatus());
        assertEquals(RequestStatus.SUBMITTED, saved.getNewStatus());
        assertNotNull(saved.getCreatedAt());
    }

    @Test
    void getRequestAuditHistory_returnsEmployeeHistoryChronologically() {
        User employee = createUser(1L, "alice@example.com", UserRole.EMPLOYEE);
        ApprovalRequest request = createRequest(10L, employee);
        AuditLog created = new AuditLog(
                employee,
                AuditAction.REQUEST_CREATED,
                request,
                null,
                RequestStatus.DRAFT);
        AuditLog submitted = new AuditLog(
                employee,
                AuditAction.REQUEST_SUBMITTED,
                request,
                RequestStatus.DRAFT,
                RequestStatus.SUBMITTED);
        when(approvalRequestRepository.findById(10L)).thenReturn(Optional.of(request));
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(employee));
        when(auditLogRepository.findByApprovalRequest_IdOrderByCreatedAtAscIdAsc(10L))
                .thenReturn(List.of(created, submitted));

        List<AuditLogResponse> result =
                auditLogService.getRequestAuditHistory(10L, "alice@example.com");

        assertEquals(2, result.size());
        assertEquals(AuditAction.REQUEST_CREATED, result.get(0).getAction());
        assertEquals(AuditAction.REQUEST_SUBMITTED, result.get(1).getAction());
        assertFalse(result.get(0).getCreatedAt().isAfter(result.get(1).getCreatedAt()));
        assertEquals(1L, result.get(0).getActorId());
        assertEquals(10L, result.get(1).getApprovalRequestId());
        assertNull(result.get(0).getPreviousStatus());
        assertEquals(RequestStatus.SUBMITTED, result.get(1).getNewStatus());
        verify(auditLogRepository)
                .findByApprovalRequest_IdOrderByCreatedAtAscIdAsc(10L);
    }

    @Test
    void getRequestAuditHistory_deniesEmployeeAccessToAnotherEmployeesRequest() {
        User owner = createUser(1L, "owner@example.com", UserRole.EMPLOYEE);
        User actor = createUser(2L, "actor@example.com", UserRole.EMPLOYEE);
        when(approvalRequestRepository.findById(10L))
                .thenReturn(Optional.of(createRequest(10L, owner)));
        when(userRepository.findByEmail("actor@example.com")).thenReturn(Optional.of(actor));

        assertThrows(
                AccessDeniedException.class,
                () -> auditLogService.getRequestAuditHistory(10L, "actor@example.com"));

        verifyNoInteractions(auditLogRepository);
    }

    @Test
    void getRequestAuditHistory_allowsManagerAssignedToRequest() {
        User employee = createUser(1L, "alice@example.com", UserRole.EMPLOYEE);
        User manager = createUser(2L, "manager@example.com", UserRole.MANAGER);
        ApprovalRequest request = createRequest(10L, employee);
        ApprovalAssignment currentAssignment =
                createAssignment(request, manager);
        when(approvalRequestRepository.findById(10L)).thenReturn(Optional.of(request));
        when(userRepository.findByEmail("manager@example.com")).thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository
                .findByApprovalRequest_IdAndStageNumber(10L, 1))
                .thenReturn(Optional.of(currentAssignment));
        when(auditLogRepository.findByApprovalRequest_IdOrderByCreatedAtAscIdAsc(10L))
                .thenReturn(List.of());

        assertEquals(
                List.of(),
                auditLogService.getRequestAuditHistory(10L, "manager@example.com"));

        verify(approvalAssignmentRepository).findByApprovalRequest_IdAndStageNumber(10L, 1);
    }

    @Test
    void getRequestAuditHistory_deniesManagerNotAssignedToRequest() {
        User employee = createUser(1L, "alice@example.com", UserRole.EMPLOYEE);
        User manager = createUser(2L, "manager@example.com", UserRole.MANAGER);
        when(approvalRequestRepository.findById(10L))
                .thenReturn(Optional.of(createRequest(10L, employee)));
        when(userRepository.findByEmail("manager@example.com")).thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository
                .findByApprovalRequest_IdAndStageNumber(10L, 1))
                .thenReturn(Optional.empty());

        assertThrows(
                AccessDeniedException.class,
                () -> auditLogService.getRequestAuditHistory(10L, "manager@example.com"));

        verifyNoInteractions(auditLogRepository);
    }

    @Test
    void getRequestAuditHistory_deniesFormerManagerAfterAssignmentReassigned() {
        User employee = createUser(1L, "alice@example.com", UserRole.EMPLOYEE);
        User formerManager = createUser(2L, "former-manager@example.com", UserRole.MANAGER);
        User currentManager = createUser(3L, "current-manager@example.com", UserRole.MANAGER);
        ApprovalRequest request = createRequest(10L, employee);
        ApprovalAssignment currentAssignment = createAssignment(request, currentManager);
        when(approvalRequestRepository.findById(10L)).thenReturn(Optional.of(request));
        when(userRepository.findByEmail("former-manager@example.com"))
                .thenReturn(Optional.of(formerManager));
        when(approvalAssignmentRepository
                .findByApprovalRequest_IdAndStageNumber(10L, 1))
                .thenReturn(Optional.of(currentAssignment));

        assertThrows(
                AccessDeniedException.class,
                () -> auditLogService.getRequestAuditHistory(
                        10L, "former-manager@example.com"));

        verifyNoInteractions(auditLogRepository);
        verify(approvalAssignmentRepository).findByApprovalRequest_IdAndStageNumber(10L, 1);
    }

    @Test
    void getRequestAuditHistory_allowsAdminWithoutAssignment() {
        User employee = createUser(1L, "alice@example.com", UserRole.EMPLOYEE);
        User admin = createUser(3L, "admin@example.com", UserRole.ADMIN);
        when(approvalRequestRepository.findById(10L))
                .thenReturn(Optional.of(createRequest(10L, employee)));
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));
        when(auditLogRepository.findByApprovalRequest_IdOrderByCreatedAtAscIdAsc(10L))
                .thenReturn(List.of());

        assertEquals(
                List.of(),
                auditLogService.getRequestAuditHistory(10L, "admin@example.com"));

        verifyNoInteractions(approvalAssignmentRepository);
    }

    @Test
    void getRequestAuditHistory_allowsFinanceReviewerAssignedToRequest() {
        User employee = createUser(1L, "alice@example.com", UserRole.EMPLOYEE);
        User finance = createUser(4L, "finance@example.com", UserRole.FINANCE);
        ApprovalRequest request = createRequest(10L, employee);
        ApprovalAssignment financeAssignment =
                new ApprovalAssignment(request, finance, 2, "Finance Review");
        when(approvalRequestRepository.findById(10L))
                .thenReturn(Optional.of(request));
        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository
                .findByApprovalRequest_IdAndStageNumber(10L, 2))
                .thenReturn(Optional.of(financeAssignment));
        when(auditLogRepository.findByApprovalRequest_IdOrderByCreatedAtAscIdAsc(10L))
                .thenReturn(List.of());

        assertEquals(
                List.of(),
                auditLogService.getRequestAuditHistory(10L, "finance@example.com"));

        verify(approvalAssignmentRepository)
                .findByApprovalRequest_IdAndStageNumber(10L, 2);
        verify(auditLogRepository)
                .findByApprovalRequest_IdOrderByCreatedAtAscIdAsc(10L);
    }

    @Test
    void getRequestAuditHistory_allowsFinanceReviewerAfterAssignmentIsApproved() {
        User employee = createUser(1L, "alice@example.com", UserRole.EMPLOYEE);
        User finance = createUser(4L, "finance@example.com", UserRole.FINANCE);
        ApprovalRequest request = createRequest(10L, employee);
        ApprovalAssignment financeAssignment =
                new ApprovalAssignment(request, finance, 2, "Finance Review");
        financeAssignment.setStatus(AssignmentStatus.APPROVED);
        AuditLog financeApproval = new AuditLog(
                finance,
                AuditAction.FINANCE_APPROVED,
                request,
                RequestStatus.IN_REVIEW,
                RequestStatus.APPROVED);
        when(approvalRequestRepository.findById(10L))
                .thenReturn(Optional.of(request));
        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository
                .findByApprovalRequest_IdAndStageNumber(10L, 2))
                .thenReturn(Optional.of(financeAssignment));
        when(auditLogRepository.findByApprovalRequest_IdOrderByCreatedAtAscIdAsc(10L))
                .thenReturn(List.of(financeApproval));

        List<AuditLogResponse> result =
                auditLogService.getRequestAuditHistory(10L, "finance@example.com");

        assertEquals(1, result.size());
        assertEquals(AuditAction.FINANCE_APPROVED, result.get(0).getAction());
        verify(approvalAssignmentRepository)
                .findByApprovalRequest_IdAndStageNumber(10L, 2);
        verify(auditLogRepository)
                .findByApprovalRequest_IdOrderByCreatedAtAscIdAsc(10L);
    }

    @Test
    void getRequestAuditHistory_deniesFinanceReviewerNotAssignedToRequest() {
        User employee = createUser(1L, "alice@example.com", UserRole.EMPLOYEE);
        User finance = createUser(4L, "finance@example.com", UserRole.FINANCE);
        User assignedFinance =
                createUser(5L, "other-finance@example.com", UserRole.FINANCE);
        ApprovalRequest request = createRequest(10L, employee);
        ApprovalAssignment financeAssignment =
                new ApprovalAssignment(request, assignedFinance, 2, "Finance Review");
        when(approvalRequestRepository.findById(10L)).thenReturn(Optional.of(request));
        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository
                .findByApprovalRequest_IdAndStageNumber(10L, 2))
                .thenReturn(Optional.of(financeAssignment));

        assertThrows(
                AccessDeniedException.class,
                () -> auditLogService.getRequestAuditHistory(10L, "finance@example.com"));

        verify(approvalAssignmentRepository)
                .findByApprovalRequest_IdAndStageNumber(10L, 2);
        verifyNoInteractions(auditLogRepository);
    }

    @Test
    void getRequestAuditHistory_throwsWhenRequestDoesNotExist() {
        when(approvalRequestRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> auditLogService.getRequestAuditHistory(99L, "alice@example.com"));

        verifyNoInteractions(userRepository, auditLogRepository);
    }

    private User createUser(Long id, String email, UserRole role) {
        User user = new User("Test User", email, "hashed-password", role);
        user.setId(id);
        return user;
    }

    private ApprovalRequest createRequest(Long id, User owner) {
        ApprovalRequest request = new ApprovalRequest(
                "Purchase laptop",
                "Need a replacement laptop",
                "Expense",
                owner);
        request.setId(id);
        return request;
    }

    private ApprovalAssignment createAssignment(ApprovalRequest request, User manager) {
        ApprovalAssignment assignment =
                new ApprovalAssignment(request, manager, 1, "Manager");
        assignment.setStatus(AssignmentStatus.PENDING);
        return assignment;
    }

}
