
package com.approvalflow.approvalflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.approvalflow.approvalflow.dto.AssignmentDecisionRequest;
import com.approvalflow.approvalflow.dto.ManagerAssignmentResponse;
import com.approvalflow.approvalflow.entity.ApprovalAssignment;
import com.approvalflow.approvalflow.entity.ApprovalRequest;
import com.approvalflow.approvalflow.entity.AssignmentDecision;
import com.approvalflow.approvalflow.entity.AssignmentStatus;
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
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class FinanceAssignmentServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ApprovalAssignmentRepository approvalAssignmentRepository;

    @Mock
    private AuditLogService auditLogService;

    @InjectMocks
    private FinanceAssignmentService financeAssignmentService;

    @Test
    void getMyAssignments_returnsMappedStage2AssignmentsForFinanceUser() {
        User finance = createUser(3L, "Finance User", "finance@example.com", UserRole.FINANCE);
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        ApprovalRequest request = createRequest(employee);
        ApprovalAssignment assignment = createAssignment(request, finance, 2, "Finance Review");
        assignment.setAssignedAt(LocalDateTime.of(2026, 12, 13, 14, 0));

        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository.findByAssignedToAndStageNumber(finance, 2))
                .thenReturn(List.of(assignment));

        List<ManagerAssignmentResponse> result =
                financeAssignmentService.getMyAssignments("finance@example.com");

        assertEquals(1, result.size());
        assertEquals(20L, result.get(0).getAssignmentId());
        assertEquals(2, result.get(0).getStageNumber());
        assertEquals("Finance Review", result.get(0).getStageName());
        verify(approvalAssignmentRepository).findByAssignedToAndStageNumber(finance, 2);
    }

    @Test
    void getMyAssignments_returnsEmptyListWhenNoAssignmentsExist() {
        User finance = createUser(3L, "Finance User", "finance@example.com", UserRole.FINANCE);

        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository.findByAssignedToAndStageNumber(finance, 2))
                .thenReturn(List.of());

        assertTrue(financeAssignmentService
                .getMyAssignments("finance@example.com")
                .isEmpty());
    }

    @Test
    void getMyAssignments_throwsWhenFinanceEmailDoesNotExist() {
        when(userRepository.findByEmail("missing@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> financeAssignmentService.getMyAssignments("missing@example.com"));

        verifyNoInteractions(approvalAssignmentRepository);
    }

    @Test
    void getMyAssignments_throwsWhenUserIsNotFinance() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);

        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));

        assertThrows(AccessDeniedException.class,
                () -> financeAssignmentService.getMyAssignments("manager@example.com"));

        verifyNoInteractions(approvalAssignmentRepository);
    }

    @Test
    void reviewAssignment_approvesRequestAndRecordsAuditTransition() {
        User finance = createUser(3L, "Finance User", "finance@example.com", UserRole.FINANCE);
        ApprovalRequest request = createRequest(
                createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE));
        ApprovalAssignment assignment = createAssignment(request, finance, 2);
        AssignmentDecisionRequest decision =
                createDecision(AssignmentDecision.APPROVED, "  Looks good.  ");
        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        ManagerAssignmentResponse result =
                financeAssignmentService.reviewAssignment(20L, "finance@example.com", decision);

        assertEquals(AssignmentStatus.APPROVED, assignment.getStatus());
        assertEquals(RequestStatus.APPROVED, request.getStatus());
        assertEquals("Looks good.", assignment.getComments());
        assertNotNull(assignment.getReviewedAt());
        assertEquals(AssignmentStatus.APPROVED, result.getAssignmentStatus());
        assertEquals(RequestStatus.APPROVED, result.getRequestStatus());
        verify(approvalAssignmentRepository).findByIdForUpdate(20L);
        verify(auditLogService).record(
                finance,
                request,
                AuditAction.FINANCE_APPROVED,
                RequestStatus.IN_REVIEW,
                RequestStatus.APPROVED);
    }

    @Test
    void reviewAssignment_approvesWithoutOptionalComments() {
        User finance = createUser(3L, "Finance User", "finance@example.com", UserRole.FINANCE);
        ApprovalAssignment assignment = createAssignment(
                createRequest(createUser(
                        1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE)),
                finance,
                2);
        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        financeAssignmentService.reviewAssignment(
                20L,
                "finance@example.com",
                createDecision(AssignmentDecision.APPROVED, null));

        assertNull(assignment.getComments());
        assertEquals(AssignmentStatus.APPROVED, assignment.getStatus());
        assertEquals(RequestStatus.APPROVED, assignment.getApprovalRequest().getStatus());
    }

    @Test
    void reviewAssignment_rejectsNullDecisionRequest() {
        User finance = createUser(3L, "Finance User", "finance@example.com", UserRole.FINANCE);
        ApprovalRequest request = createRequest(
                createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE));
        ApprovalAssignment assignment = createAssignment(request, finance, 2);
        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        assertThrows(
                InvalidRequestStateException.class,
                () -> financeAssignmentService.reviewAssignment(
                        20L, "finance@example.com", null));

        assertEquals(AssignmentStatus.PENDING, assignment.getStatus());
        assertEquals(RequestStatus.IN_REVIEW, request.getStatus());
        verifyNoInteractions(auditLogService);
    }

    @Test
    void reviewAssignment_rejectsNullDecision() {
        User finance = createUser(3L, "Finance User", "finance@example.com", UserRole.FINANCE);
        ApprovalRequest request = createRequest(
                createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE));
        ApprovalAssignment assignment = createAssignment(request, finance, 2);
        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        assertThrows(
                InvalidRequestStateException.class,
                () -> financeAssignmentService.reviewAssignment(
                        20L,
                        "finance@example.com",
                        createDecision(null, null)));

        assertEquals(AssignmentStatus.PENDING, assignment.getStatus());
        assertEquals(RequestStatus.IN_REVIEW, request.getStatus());
        verifyNoInteractions(auditLogService);
    }

    @Test
    void reviewAssignment_rejectsRequestAndRecordsAuditTransition() {
        User finance = createUser(3L, "Finance User", "finance@example.com", UserRole.FINANCE);
        ApprovalRequest request = createRequest(
                createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE));
        ApprovalAssignment assignment = createAssignment(request, finance, 2);
        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        financeAssignmentService.reviewAssignment(
                20L,
                "finance@example.com",
                createDecision(AssignmentDecision.REJECTED, "  Not approved.  "));

        assertEquals(AssignmentStatus.REJECTED, assignment.getStatus());
        assertEquals(RequestStatus.REJECTED, request.getStatus());
        assertEquals("Not approved.", assignment.getComments());
        assertNotNull(assignment.getReviewedAt());
        verify(approvalAssignmentRepository).findByIdForUpdate(20L);
        verify(auditLogService).record(
                finance,
                request,
                AuditAction.FINANCE_REJECTED,
                RequestStatus.IN_REVIEW,
                RequestStatus.REJECTED);
    }

    @Test
    void reviewAssignment_rejectsWithoutComments() {
        User finance = createUser(3L, "Finance User", "finance@example.com", UserRole.FINANCE);
        ApprovalRequest request = createRequest(
                createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE));
        ApprovalAssignment assignment = createAssignment(request, finance, 2);
        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        assertThrows(
                InvalidRequestStateException.class,
                () -> financeAssignmentService.reviewAssignment(
                        20L,
                        "finance@example.com",
                        createDecision(AssignmentDecision.REJECTED, "   ")));

        assertEquals(AssignmentStatus.PENDING, assignment.getStatus());
        assertEquals(RequestStatus.IN_REVIEW, request.getStatus());
        assertNull(assignment.getReviewedAt());
        verifyNoInteractions(auditLogService);
    }

    @Test
    void reviewAssignment_rejectsChangesRequestedAsUnsupported() {
        User finance = createUser(3L, "Finance User", "finance@example.com", UserRole.FINANCE);
        ApprovalAssignment assignment = createAssignment(
                createRequest(createUser(
                        1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE)),
                finance,
                2);
        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        assertThrows(
                InvalidRequestStateException.class,
                () -> financeAssignmentService.reviewAssignment(
                        20L,
                        "finance@example.com",
                        createDecision(
                                AssignmentDecision.CHANGES_REQUESTED, "Please update.")));

        assertEquals(AssignmentStatus.PENDING, assignment.getStatus());
        assertEquals(RequestStatus.IN_REVIEW, assignment.getApprovalRequest().getStatus());
        verifyNoInteractions(auditLogService);
    }

    @Test
    void reviewAssignment_throwsWhenFinanceUserDoesNotExist() {
        when(userRepository.findByEmail("missing@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> financeAssignmentService.reviewAssignment(
                        20L,
                        "missing@example.com",
                        createDecision(AssignmentDecision.APPROVED, null)));

        verifyNoInteractions(approvalAssignmentRepository, auditLogService);
    }

    @Test
    void reviewAssignment_throwsWhenUserIsNotFinance() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);
        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));

        assertThrows(
                AccessDeniedException.class,
                () -> financeAssignmentService.reviewAssignment(
                        20L,
                        "manager@example.com",
                        createDecision(AssignmentDecision.APPROVED, null)));

        verifyNoInteractions(approvalAssignmentRepository, auditLogService);
    }

    @Test
    void reviewAssignment_throwsWhenAssignmentDoesNotExist() {
        User finance = createUser(3L, "Finance User", "finance@example.com", UserRole.FINANCE);
        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> financeAssignmentService.reviewAssignment(
                        20L,
                        "finance@example.com",
                        createDecision(AssignmentDecision.APPROVED, null)));
    }

    @Test
    void reviewAssignment_deniesAssignmentOwnedByAnotherFinanceUser() {
        User finance = createUser(3L, "Finance User", "finance@example.com", UserRole.FINANCE);
        User otherFinance =
                createUser(4L, "Other Finance", "other@example.com", UserRole.FINANCE);
        ApprovalAssignment assignment = createAssignment(
                createRequest(createUser(
                        1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE)),
                otherFinance,
                2);
        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        assertThrows(
                AccessDeniedException.class,
                () -> financeAssignmentService.reviewAssignment(
                        20L,
                        "finance@example.com",
                        createDecision(AssignmentDecision.APPROVED, null)));

        assertEquals(AssignmentStatus.PENDING, assignment.getStatus());
        verifyNoInteractions(auditLogService);
    }

    @Test
    void reviewAssignment_rejectsNonStage2Assignment() {
        User finance = createUser(3L, "Finance User", "finance@example.com", UserRole.FINANCE);
        ApprovalAssignment assignment = createAssignment(
                createRequest(createUser(
                        1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE)),
                finance,
                1);
        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        assertThrows(
                InvalidRequestStateException.class,
                () -> financeAssignmentService.reviewAssignment(
                        20L,
                        "finance@example.com",
                        createDecision(AssignmentDecision.APPROVED, null)));

        assertEquals(AssignmentStatus.PENDING, assignment.getStatus());
        verifyNoInteractions(auditLogService);
    }

    @Test
    void reviewAssignment_rejectsAlreadyReviewedAssignment() {
        User finance = createUser(3L, "Finance User", "finance@example.com", UserRole.FINANCE);
        ApprovalAssignment assignment = createAssignment(
                createRequest(createUser(
                        1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE)),
                finance,
                2);
        assignment.setStatus(AssignmentStatus.APPROVED);
        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        assertThrows(
                InvalidRequestStateException.class,
                () -> financeAssignmentService.reviewAssignment(
                        20L,
                        "finance@example.com",
                        createDecision(AssignmentDecision.REJECTED, "Not approved.")));

        assertEquals(AssignmentStatus.APPROVED, assignment.getStatus());
        verifyNoInteractions(auditLogService);
    }

    @Test
    void reviewAssignment_rejectsWhenRequestIsNotInReview() {
        User finance = createUser(3L, "Finance User", "finance@example.com", UserRole.FINANCE);
        ApprovalRequest request = createRequest(
                createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE));
        request.setStatus(RequestStatus.SUBMITTED);
        ApprovalAssignment assignment = createAssignment(request, finance, 2);
        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository.findByIdForUpdate(20L))
                .thenReturn(Optional.of(assignment));

        assertThrows(
                InvalidRequestStateException.class,
                () -> financeAssignmentService.reviewAssignment(
                        20L,
                        "finance@example.com",
                        createDecision(AssignmentDecision.APPROVED, null)));

        assertEquals(AssignmentStatus.PENDING, assignment.getStatus());
        assertEquals(RequestStatus.SUBMITTED, request.getStatus());
        verifyNoInteractions(auditLogService);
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
        request.setStatus(RequestStatus.IN_REVIEW);
        return request;
    }

    private ApprovalAssignment createAssignment(
            ApprovalRequest request, User assignedTo, Integer stageNumber) {
        return createAssignment(
                request,
                assignedTo,
                stageNumber,
                stageNumber == 2 ? "Finance Review" : "Manager Review");
    }

    private ApprovalAssignment createAssignment(
            ApprovalRequest request,
            User assignedTo,
            Integer stageNumber,
            String stageName) {
        ApprovalAssignment assignment = new ApprovalAssignment(
                request, assignedTo, stageNumber, stageName);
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
