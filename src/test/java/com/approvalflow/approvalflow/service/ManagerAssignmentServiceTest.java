
package com.approvalflow.approvalflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.approvalflow.approvalflow.dto.ManagerAssignmentResponse;
import com.approvalflow.approvalflow.dto.AssignmentDecisionRequest;
import com.approvalflow.approvalflow.entity.ApprovalAssignment;
import com.approvalflow.approvalflow.entity.ApprovalRequest;
import com.approvalflow.approvalflow.entity.AssignmentStatus;
import com.approvalflow.approvalflow.entity.AssignmentDecision;
import com.approvalflow.approvalflow.entity.AuditAction;
import com.approvalflow.approvalflow.entity.RequestStatus;
import com.approvalflow.approvalflow.entity.User;
import com.approvalflow.approvalflow.entity.UserRole;
import com.approvalflow.approvalflow.exception.InvalidRequestStateException;
import com.approvalflow.approvalflow.repository.ApprovalAssignmentRepository;
import com.approvalflow.approvalflow.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class ManagerAssignmentServiceTest {

    @Mock
    private ApprovalAssignmentRepository approvalAssignmentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditLogService auditLogService;

    @InjectMocks
    private ManagerAssignmentService managerAssignmentService;

    @Test
    void getMyAssignments_returnsMappedAssignmentsForManager() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        ApprovalRequest request = createRequest(employee);

        LocalDateTime assignedAt = LocalDateTime.of(2026, 1, 15, 10, 30);
        ApprovalAssignment assignment = createAssignment(request, manager);
        assignment.setAssignedAt(assignedAt);

        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository.findByAssignedTo(manager))
                .thenReturn(List.of(assignment));

        List<ManagerAssignmentResponse> result =
                managerAssignmentService.getMyAssignments("manager@example.com");

        assertEquals(1, result.size());
        ManagerAssignmentResponse response = result.get(0);
        assertEquals(20L, response.getAssignmentId());
        assertEquals(10L, response.getRequestId());
        assertEquals("Purchase laptop", response.getRequestTitle());
        assertEquals("Need a replacement laptop", response.getRequestDescription());
        assertEquals("Expense", response.getRequestType());
        assertEquals("Alice Smith", response.getEmployeeName());
        assertEquals("alice@example.com", response.getEmployeeEmail());
        assertEquals(RequestStatus.SUBMITTED, response.getRequestStatus());
        assertEquals(1, response.getStageNumber());
        assertEquals("Manager Review", response.getStageName());
        assertEquals(AssignmentStatus.PENDING, response.getAssignmentStatus());
        assertEquals(assignedAt, response.getAssignedAt());

        verify(approvalAssignmentRepository).findByAssignedTo(manager);
    }

    @Test
    void getMyAssignments_returnsEmptyListWhenManagerHasNoAssignments() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);

        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository.findByAssignedTo(manager))
                .thenReturn(List.of());

        List<ManagerAssignmentResponse> result =
                managerAssignmentService.getMyAssignments("manager@example.com");

        assertTrue(result.isEmpty());
    }

    @Test
    void getMyAssignments_throwsWhenManagerEmailDoesNotExist() {
        when(userRepository.findByEmail("missing@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> managerAssignmentService.getMyAssignments("missing@example.com"));

        verifyNoInteractions(approvalAssignmentRepository);
    }

    @Test
    void getMyAssignments_throwsWhenUserIsNotManager() {
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);

        when(userRepository.findByEmail("alice@example.com"))
                .thenReturn(Optional.of(employee));

        assertThrows(AccessDeniedException.class,
                () -> managerAssignmentService.getMyAssignments("alice@example.com"));

        verifyNoInteractions(approvalAssignmentRepository);
    }

    @Test
    void reviewAssignment_approvesAssignmentSuccessfully() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        User financeReviewer = createUser(
                3L, "Finance Reviewer", "finance@example.com", UserRole.FINANCE);
        employee.setFinanceReviewer(financeReviewer);
        ApprovalRequest request = createRequest(employee);
        ApprovalAssignment assignment = createAssignment(request, manager);

        AssignmentDecisionRequest decision =
                createDecision(AssignmentDecision.APPROVED, "Looks good.");

        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        ManagerAssignmentResponse response = managerAssignmentService.reviewAssignment(
                20L, "manager@example.com", decision);

        assertEquals(AssignmentStatus.APPROVED, assignment.getStatus());
        assertEquals(RequestStatus.IN_REVIEW, request.getStatus());
        assertEquals("Looks good.", assignment.getComments());
        assertTrue(assignment.getReviewedAt() != null);
        assertEquals(AssignmentStatus.APPROVED, response.getAssignmentStatus());
        verify(approvalAssignmentRepository).save(argThat(financeAssignment ->
                financeAssignment.getApprovalRequest() == request
                        && financeAssignment.getAssignedTo() == financeReviewer
                        && Integer.valueOf(2).equals(financeAssignment.getStageNumber())
                        && "Finance Review".equals(financeAssignment.getStageName())
                        && financeAssignment.getStatus() == AssignmentStatus.PENDING));
        verify(auditLogService).record(
                manager,
                request,
                AuditAction.MANAGER_APPROVED,
                RequestStatus.SUBMITTED,
                RequestStatus.IN_REVIEW);
    }

    @Test
    void reviewAssignment_rejectsApprovalWhenFinanceReviewerIsMissingWithoutModifyingEntities() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);
        ApprovalRequest request = createRequest(
                createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE));
        ApprovalAssignment assignment = createAssignment(request, manager);

        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        assertThrows(
                InvalidRequestStateException.class,
                () -> managerAssignmentService.reviewAssignment(
                        20L,
                        "manager@example.com",
                        createDecision(AssignmentDecision.APPROVED, "Looks good.")));

        assertEquals(AssignmentStatus.PENDING, assignment.getStatus());
        assertEquals(RequestStatus.SUBMITTED, request.getStatus());
        assertNull(assignment.getComments());
        assertNull(assignment.getReviewedAt());
        verify(approvalAssignmentRepository, never()).save(any(ApprovalAssignment.class));
        verifyNoInteractions(auditLogService);
    }

    @Test
    void reviewAssignment_rejectsApprovalWhenFinanceReviewerIsInactiveWithoutModifyingEntities() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        User financeReviewer = createUser(
                3L, "Finance Reviewer", "finance@example.com", UserRole.FINANCE);
        financeReviewer.setActive(false);
        employee.setFinanceReviewer(financeReviewer);
        ApprovalRequest request = createRequest(employee);
        ApprovalAssignment assignment = createAssignment(request, manager);

        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        assertThrows(
                InvalidRequestStateException.class,
                () -> managerAssignmentService.reviewAssignment(
                        20L,
                        "manager@example.com",
                        createDecision(AssignmentDecision.APPROVED, "Looks good.")));

        assertEquals(AssignmentStatus.PENDING, assignment.getStatus());
        assertEquals(RequestStatus.SUBMITTED, request.getStatus());
        assertNull(assignment.getComments());
        assertNull(assignment.getReviewedAt());
        verify(approvalAssignmentRepository, never()).save(any(ApprovalAssignment.class));
        verifyNoInteractions(auditLogService);
    }

    @Test
    void reviewAssignment_rejectsApprovalWhenReviewerIsNotFinanceWithoutModifyingEntities() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        User reviewer = createUser(3L, "Other Reviewer", "other@example.com", UserRole.MANAGER);
        employee.setFinanceReviewer(reviewer);
        ApprovalRequest request = createRequest(employee);
        ApprovalAssignment assignment = createAssignment(request, manager);

        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        assertThrows(
                InvalidRequestStateException.class,
                () -> managerAssignmentService.reviewAssignment(
                        20L,
                        "manager@example.com",
                        createDecision(AssignmentDecision.APPROVED, "Looks good.")));

        assertEquals(AssignmentStatus.PENDING, assignment.getStatus());
        assertEquals(RequestStatus.SUBMITTED, request.getStatus());
        assertNull(assignment.getComments());
        assertNull(assignment.getReviewedAt());
        verify(approvalAssignmentRepository, never()).save(any(ApprovalAssignment.class));
        verifyNoInteractions(auditLogService);
    }

    @Test
    void reviewAssignment_recordsManagerRejection() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);
        ApprovalRequest request = createRequest(
                createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE));
        ApprovalAssignment assignment = createAssignment(request, manager);
        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        managerAssignmentService.reviewAssignment(
                20L,
                "manager@example.com",
                createDecision(AssignmentDecision.REJECTED, "Not approved."));

        verify(auditLogService).record(
                manager,
                request,
                AuditAction.MANAGER_REJECTED,
                RequestStatus.SUBMITTED,
                RequestStatus.REJECTED);
    }

    @Test
    void reviewAssignment_recordsChangesRequestedDecision() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);
        ApprovalRequest request = createRequest(
                createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE));
        ApprovalAssignment assignment = createAssignment(request, manager);
        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        managerAssignmentService.reviewAssignment(
                20L,
                "manager@example.com",
                createDecision(AssignmentDecision.CHANGES_REQUESTED, "Add a vendor quote."));

        verify(auditLogService).record(
                manager,
                request,
                AuditAction.MANAGER_CHANGES_REQUESTED,
                RequestStatus.SUBMITTED,
                RequestStatus.CHANGES_REQUESTED);
    }

    @ParameterizedTest
    @EnumSource(
            value = RequestStatus.class,
            names = {
                "DRAFT",
                "IN_REVIEW",
                "APPROVED",
                "REJECTED",
                "CHANGES_REQUESTED",
                "CANCELLED"
            })
    void reviewAssignment_rejectsWhenRequestIsNotSubmitted(RequestStatus requestStatus) {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);
        ApprovalRequest request = createRequest(
                createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE));
        request.setStatus(requestStatus);
        ApprovalAssignment assignment = createAssignment(request, manager);
        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        assertThrows(
                InvalidRequestStateException.class,
                () -> managerAssignmentService.reviewAssignment(
                        20L,
                        "manager@example.com",
                        createDecision(AssignmentDecision.APPROVED, null)));

        assertEquals(AssignmentStatus.PENDING, assignment.getStatus());
        assertEquals(requestStatus, request.getStatus());
        assertNull(assignment.getComments());
        assertNull(assignment.getReviewedAt());
        verifyNoInteractions(auditLogService);
    }

    @Test
    void reviewAssignment_rejectsWhenCommentsAreMissing() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);
        ApprovalAssignment assignment = createAssignment(
                createRequest(createUser(1L, "Alice", "alice@example.com", UserRole.EMPLOYEE)),
                manager);

        AssignmentDecisionRequest decision = createDecision(AssignmentDecision.REJECTED, " ");

        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        assertThrows(InvalidRequestStateException.class,
                () -> managerAssignmentService.reviewAssignment(
                        20L, "manager@example.com", decision));

        assertEquals(AssignmentStatus.PENDING, assignment.getStatus());
        verifyNoInteractions(auditLogService);
    }

    @Test
    void reviewAssignment_rejectsChangesRequestWhenCommentsAreMissing() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);
        ApprovalAssignment assignment = createAssignment(
                createRequest(createUser(1L, "Alice", "alice@example.com", UserRole.EMPLOYEE)),
                manager);

        AssignmentDecisionRequest decision =
                createDecision(AssignmentDecision.CHANGES_REQUESTED, null);

        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        assertThrows(InvalidRequestStateException.class,
                () -> managerAssignmentService.reviewAssignment(
                        20L, "manager@example.com", decision));

        assertEquals(AssignmentStatus.PENDING, assignment.getStatus());
    }

    @Test
    void reviewAssignment_throwsWhenAssignmentDoesNotExist() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);

        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository.findByIdForUpdate(99L))
                .thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> managerAssignmentService.reviewAssignment(
                        99L,
                        "manager@example.com",
                        createDecision(AssignmentDecision.APPROVED, null)));
    }

    @Test
    void reviewAssignment_deniesAnotherManagersAssignment() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);
        User otherManager = createUser(3L, "Other Manager",
                "other@example.com", UserRole.MANAGER);

        ApprovalAssignment assignment = createAssignment(
                createRequest(createUser(1L, "Alice", "alice@example.com", UserRole.EMPLOYEE)),
                otherManager);

        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        assertThrows(AccessDeniedException.class,
                () -> managerAssignmentService.reviewAssignment(
                        20L,
                        "manager@example.com",
                        createDecision(AssignmentDecision.APPROVED, null)));

        assertEquals(AssignmentStatus.PENDING, assignment.getStatus());
    }

    @Test
    void reviewAssignment_rejectsNullDecisionRequest() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);
        ApprovalAssignment assignment = createAssignment(
                createRequest(createUser(1L, "Alice", "alice@example.com", UserRole.EMPLOYEE)),
                manager);
        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        InvalidRequestStateException exception = assertThrows(
                InvalidRequestStateException.class,
                () -> managerAssignmentService.reviewAssignment(
                        20L, "manager@example.com", null));

        assertEquals("Decision is required", exception.getMessage());
        assertEquals(AssignmentStatus.PENDING, assignment.getStatus());
        verifyNoInteractions(auditLogService);
    }

    @Test
    void reviewAssignment_rejectsNullDecision() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);
        ApprovalAssignment assignment = createAssignment(
                createRequest(createUser(1L, "Alice", "alice@example.com", UserRole.EMPLOYEE)),
                manager);
        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        InvalidRequestStateException exception = assertThrows(
                InvalidRequestStateException.class,
                () -> managerAssignmentService.reviewAssignment(
                        20L, "manager@example.com", createDecision(null, null)));

        assertEquals("Decision is required", exception.getMessage());
        assertEquals(AssignmentStatus.PENDING, assignment.getStatus());
        verifyNoInteractions(auditLogService);
    }

    @Test
    void reviewAssignment_rejectsNonStageOneManagerAssignment() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);
        ApprovalAssignment assignment = createAssignment(
                createRequest(createUser(1L, "Alice", "alice@example.com", UserRole.EMPLOYEE)),
                manager);
        assignment.setStageNumber(2);
        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        InvalidRequestStateException exception = assertThrows(
                InvalidRequestStateException.class,
                () -> managerAssignmentService.reviewAssignment(
                        20L,
                        "manager@example.com",
                        createDecision(AssignmentDecision.APPROVED, "Looks good.")));

        assertEquals(
                "Only stage 1 Manager assignments can be reviewed",
                exception.getMessage());
        assertEquals(AssignmentStatus.PENDING, assignment.getStatus());
        verifyNoInteractions(auditLogService);
        verify(approvalAssignmentRepository, never()).save(any(ApprovalAssignment.class));
    }

    @Test
    void reviewAssignment_rejectsAlreadyReviewedAssignment() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);
        ApprovalAssignment assignment = createAssignment(
                createRequest(createUser(1L, "Alice", "alice@example.com", UserRole.EMPLOYEE)),
                manager);
        assignment.setStatus(AssignmentStatus.APPROVED);

        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        assertThrows(InvalidRequestStateException.class,
                () -> managerAssignmentService.reviewAssignment(
                        20L,
                        "manager@example.com",
                        createDecision(AssignmentDecision.REJECTED, "Not approved")));

        assertEquals(AssignmentStatus.APPROVED, assignment.getStatus());
    }

    private User createUser(Long id, String name, String email, UserRole role) {
        User user = new User(name, email, "hashed-password", role);
        user.setId(id);
        return user;
    }

    private ApprovalRequest createRequest(User employee) {
        ApprovalRequest request = new ApprovalRequest(
                "Purchase laptop",
                "Need a replacement laptop",
                "Expense",
                employee);
        request.setId(10L);
        request.setStatus(RequestStatus.SUBMITTED);
        return request;
    }

    private ApprovalAssignment createAssignment(ApprovalRequest request, User manager) {
        ApprovalAssignment assignment = new ApprovalAssignment(
                request, manager, 1, "Manager Review");
        assignment.setId(20L);
        assignment.setStatus(AssignmentStatus.PENDING);
        return assignment;
    }

    private AssignmentDecisionRequest createDecision(
            AssignmentDecision decision, String comments) {
        AssignmentDecisionRequest request = new AssignmentDecisionRequest();
        request.setDecision(decision);
        request.setComments(comments);
        return request;
    }
}
