package com.approvalflow.approvalflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.approvalflow.approvalflow.entity.ApprovalAssignment;
import com.approvalflow.approvalflow.entity.ApprovalRequest;
import com.approvalflow.approvalflow.entity.AssignmentStatus;
import com.approvalflow.approvalflow.entity.AuditAction;
import com.approvalflow.approvalflow.entity.RequestStatus;
import com.approvalflow.approvalflow.entity.User;
import com.approvalflow.approvalflow.entity.UserRole;
import com.approvalflow.approvalflow.exception.InvalidApprovalRequestException;
import com.approvalflow.approvalflow.exception.InvalidRequestStateException;
import com.approvalflow.approvalflow.repository.ApprovalAssignmentRepository;
import com.approvalflow.approvalflow.repository.ApprovalRequestRepository;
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
class ApprovalRequestServiceTest {

    @Mock
    private ApprovalAssignmentRepository approvalAssignmentRepository;

    @Mock
    private ApprovalRequestRepository approvalRequestRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditLogService auditLogService;

    @InjectMocks
    private ApprovalRequestService approvalRequestService;

    @Test
    void createRequest_savesDraftRequestForEmployee() {
        User employee = createUser(1L);
        ApprovalRequest savedRequest = new ApprovalRequest(
                "Purchase laptop",
                "Need a replacement laptop",
                "Expense",
                employee);
        savedRequest.setId(10L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(employee));
        when(approvalRequestRepository.save(org.mockito.ArgumentMatchers.any(
                ApprovalRequest.class))).thenReturn(savedRequest);

        ApprovalRequest result = approvalRequestService.createRequest(
                "Purchase laptop",
                "Need a replacement laptop",
                "Expense",
                1L);

        assertSame(savedRequest, result);
        assertEquals(RequestStatus.DRAFT, result.getStatus());
        assertSame(employee, result.getSubmittedBy());
        verify(approvalRequestRepository).save(org.mockito.ArgumentMatchers.argThat(request ->
                "Purchase laptop".equals(request.getTitle())
                        && "Need a replacement laptop".equals(request.getDescription())
                        && "Expense".equals(request.getRequestType())
                        && employee == request.getSubmittedBy()
                        && RequestStatus.DRAFT == request.getStatus()));
        verify(auditLogService).record(
                employee,
                savedRequest,
                AuditAction.REQUEST_CREATED,
                null,
                RequestStatus.DRAFT);
    }

    @Test
    void createRequest_throwsEntityNotFoundExceptionWhenEmployeeMissing() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        EntityNotFoundException exception = assertThrows(
                EntityNotFoundException.class,
                () -> approvalRequestService.createRequest(
                        "Title",
                        "Description",
                        "Expense",
                        99L));

        assertEquals("User not found with id: 99", exception.getMessage());
    }

    @Test
    void getMyRequests_returnsOnlyOwnRequests() {
        User employee = createUser(1L);
        ApprovalRequest request = createRequest(10L, employee);
        when(userRepository.findById(1L)).thenReturn(Optional.of(employee));
        when(approvalRequestRepository.findBySubmittedBy(employee))
                .thenReturn(List.of(request));

        List<ApprovalRequest> result = approvalRequestService.getMyRequests(1L);

        assertEquals(1, result.size());
        assertSame(request, result.get(0));
    }

    @Test
    void getMyRequestById_returnsOwnedRequest() {
        User employee = createUser(1L);
        ApprovalRequest request = createRequest(10L, employee);
        when(approvalRequestRepository.findById(10L)).thenReturn(Optional.of(request));

        ApprovalRequest result = approvalRequestService.getMyRequestById(10L, 1L);

        assertSame(request, result);
    }

    @Test
    void getMyRequestById_throwsAccessDeniedWhenRequestBelongsToAnotherEmployee() {
        User employee = createUser(2L);
        ApprovalRequest request = createRequest(10L, employee);
        when(approvalRequestRepository.findById(10L)).thenReturn(Optional.of(request));

        assertThrows(
                AccessDeniedException.class,
                () -> approvalRequestService.getMyRequestById(10L, 1L));
    }

    @Test
    void getMyRequestById_throwsEntityNotFoundExceptionWhenRequestMissing() {
        when(approvalRequestRepository.findById(99L)).thenReturn(Optional.empty());

        EntityNotFoundException exception = assertThrows(
                EntityNotFoundException.class,
                () -> approvalRequestService.getMyRequestById(99L, 1L));

        assertEquals("Approval request not found with id: 99", exception.getMessage());
    }

    @Test
    void submitMyRequest_changesDraftRequestToSubmittedUsingLockedLookup() {
        User employee = createUser(1L);
        User manager = createUser(2L);
        manager.setRole(UserRole.MANAGER);
        employee.setManager(manager);
        ApprovalRequest request = createRequest(10L, employee);
        when(approvalRequestRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(request));

        ApprovalRequest result = approvalRequestService.submitMyRequest(10L, 1L);

        assertSame(request, result);
        assertEquals(RequestStatus.SUBMITTED, result.getStatus());
        verify(approvalRequestRepository).findByIdForUpdate(10L);
        verify(approvalAssignmentRepository).save(argThat(assignment ->
                assignment.getApprovalRequest() == request
                        && assignment.getAssignedTo() == manager
                        && Integer.valueOf(1).equals(assignment.getStageNumber())
                        && "Manager".equals(assignment.getStageName())
                        && assignment.getStatus() == AssignmentStatus.PENDING));
        verify(auditLogService).record(
                employee,
                request,
                AuditAction.REQUEST_SUBMITTED,
                RequestStatus.DRAFT,
                RequestStatus.SUBMITTED);
    }

    @Test
    void submitMyRequest_rejectsRequestWhenEmployeeHasNoManager() {
        User employee = createUser(1L);
        ApprovalRequest request = createRequest(10L, employee);
        when(approvalRequestRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(request));

        InvalidRequestStateException exception = assertThrows(
                InvalidRequestStateException.class,
                () -> approvalRequestService.submitMyRequest(10L, 1L));

        assertEquals(
                "A manager must be assigned before submitting this approval request",
                exception.getMessage());
        assertEquals(RequestStatus.DRAFT, request.getStatus());
        verify(approvalAssignmentRepository, never()).save(any(ApprovalAssignment.class));
        verifyNoInteractions(auditLogService);
    }

    @Test
    void submitMyRequest_throwsEntityNotFoundExceptionWhenRequestMissing() {
        when(approvalRequestRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        EntityNotFoundException exception = assertThrows(
                EntityNotFoundException.class,
                () -> approvalRequestService.submitMyRequest(99L, 1L));

        assertEquals("Approval request not found with id: 99", exception.getMessage());
        verify(approvalRequestRepository).findByIdForUpdate(99L);
        verify(approvalAssignmentRepository, never()).save(any(ApprovalAssignment.class));
    }

    @Test
    void submitMyRequest_throwsAccessDeniedWhenRequestBelongsToAnotherEmployee() {
        User owner = createUser(2L);
        ApprovalRequest request = createRequest(10L, owner);
        when(approvalRequestRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(request));

        assertThrows(
                AccessDeniedException.class,
                () -> approvalRequestService.submitMyRequest(10L, 1L));

        assertEquals(RequestStatus.DRAFT, request.getStatus());
        verify(approvalAssignmentRepository, never()).save(any(ApprovalAssignment.class));
    }

    @Test
    void submitMyRequest_rejectsAlreadySubmittedRequest() {
        User employee = createUser(1L);
        ApprovalRequest request = createRequest(10L, employee);
        request.setStatus(RequestStatus.SUBMITTED);
        when(approvalRequestRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(request));

        assertThrows(
                InvalidRequestStateException.class,
                () -> approvalRequestService.submitMyRequest(10L, 1L));

        assertEquals(RequestStatus.SUBMITTED, request.getStatus());
        verify(approvalAssignmentRepository, never()).save(any(ApprovalAssignment.class));
    }

    @Test
    void submitMyRequest_rejectsApprovedRequest() {
        User employee = createUser(1L);
        ApprovalRequest request = createRequest(10L, employee);
        request.setStatus(RequestStatus.APPROVED);
        when(approvalRequestRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(request));

        assertThrows(
                InvalidRequestStateException.class,
                () -> approvalRequestService.submitMyRequest(10L, 1L));

        assertEquals(RequestStatus.APPROVED, request.getStatus());
        verify(approvalAssignmentRepository, never()).save(any(ApprovalAssignment.class));
    }

    @Test
    void resubmitMyRequest_updatesRequestAndResetsExistingManagerAssignment() {
        User employee = createUser(1L);
        User previousManager = createUser(2L);
        previousManager.setRole(UserRole.MANAGER);
        User currentManager = createUser(3L);
        currentManager.setRole(UserRole.MANAGER);
        employee.setManager(currentManager);
        ApprovalRequest request = createRequest(10L, employee);
        request.setStatus(RequestStatus.CHANGES_REQUESTED);
        ApprovalAssignment assignment =
                new ApprovalAssignment(request, previousManager, 1, "Manager");
        assignment.setStatus(AssignmentStatus.CHANGES_REQUESTED);
        assignment.setAssignedAt(LocalDateTime.of(2026, 12, 1, 10, 0));
        assignment.setReviewedAt(LocalDateTime.of(2026, 12, 2, 10, 0));
        assignment.setComments("Please include the vendor quote.");
        when(approvalAssignmentRepository.findByApprovalRequestIdAndStageNumberForUpdate(10L, 1))
                .thenReturn(Optional.of(assignment));
        when(approvalRequestRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(request));

        ApprovalRequest result = approvalRequestService.resubmitMyRequest(
                10L,
                1L,
                "Updated request",
                "Updated details",
                "Equipment");

        assertSame(request, result);
        assertEquals("Updated request", request.getTitle());
        assertEquals("Updated details", request.getDescription());
        assertEquals("Equipment", request.getRequestType());
        assertEquals(RequestStatus.SUBMITTED, request.getStatus());
        assertSame(currentManager, assignment.getAssignedTo());
        assertEquals(AssignmentStatus.PENDING, assignment.getStatus());
        assertTrue(assignment.getAssignedAt().isAfter(
                LocalDateTime.of(2026, 12, 1, 10, 0)));
        assertNull(assignment.getReviewedAt());
        assertEquals("Please include the vendor quote.", assignment.getComments());
        verify(approvalAssignmentRepository)
                .findByApprovalRequestIdAndStageNumberForUpdate(10L, 1);
        verify(approvalAssignmentRepository, never()).save(any(ApprovalAssignment.class));
        verify(auditLogService).record(
                employee,
                request,
                AuditAction.EMPLOYEE_RESUBMITTED,
                RequestStatus.CHANGES_REQUESTED,
                RequestStatus.SUBMITTED);
    }

    @Test
    void resubmitMyRequest_rejectsWhenEmployeeHasNoManager() {
        User employee = createUser(1L);
        User previousManager = createUser(2L);
        previousManager.setRole(UserRole.MANAGER);
        ApprovalRequest request = createRequest(10L, employee);
        request.setStatus(RequestStatus.CHANGES_REQUESTED);
        ApprovalAssignment assignment =
                new ApprovalAssignment(request, previousManager, 1, "Manager");
        assignment.setStatus(AssignmentStatus.CHANGES_REQUESTED);
        when(approvalAssignmentRepository.findByApprovalRequestIdAndStageNumberForUpdate(10L, 1))
                .thenReturn(Optional.of(assignment));
        when(approvalRequestRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(request));

        assertThrows(
                InvalidRequestStateException.class,
                () -> approvalRequestService.resubmitMyRequest(
                        10L, 1L, "Title", "Description", "Expense"));

        assertEquals(RequestStatus.CHANGES_REQUESTED, request.getStatus());
        assertEquals(AssignmentStatus.CHANGES_REQUESTED, assignment.getStatus());
        assertSame(previousManager, assignment.getAssignedTo());
        verify(approvalAssignmentRepository, never()).save(any(ApprovalAssignment.class));
        verifyNoInteractions(auditLogService);
    }

    @Test
    void resubmitMyRequest_rejectsWhenCurrentManagerIsNotManager() {
        User employee = createUser(1L);
        User previousManager = createUser(2L);
        previousManager.setRole(UserRole.MANAGER);
        User currentManager = createUser(3L);
        employee.setManager(currentManager);
        ApprovalRequest request = createRequest(10L, employee);
        request.setStatus(RequestStatus.CHANGES_REQUESTED);
        ApprovalAssignment assignment =
                new ApprovalAssignment(request, previousManager, 1, "Manager");
        assignment.setStatus(AssignmentStatus.CHANGES_REQUESTED);
        when(approvalAssignmentRepository.findByApprovalRequestIdAndStageNumberForUpdate(10L, 1))
                .thenReturn(Optional.of(assignment));
        when(approvalRequestRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(request));

        assertThrows(
                InvalidRequestStateException.class,
                () -> approvalRequestService.resubmitMyRequest(
                        10L, 1L, "Title", "Description", "Expense"));

        assertEquals(RequestStatus.CHANGES_REQUESTED, request.getStatus());
        assertEquals(AssignmentStatus.CHANGES_REQUESTED, assignment.getStatus());
        assertSame(previousManager, assignment.getAssignedTo());
        verify(approvalAssignmentRepository, never()).save(any(ApprovalAssignment.class));
        verifyNoInteractions(auditLogService);
    }

    @Test
    void resubmitMyRequest_throwsEntityNotFoundWhenRequestMissing() {
        when(approvalRequestRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> approvalRequestService.resubmitMyRequest(
                        99L, 1L, "Title", "Description", "Expense"));
    }

    @Test
    void resubmitMyRequest_deniesEmployeeWhenRequestBelongsToAnotherEmployee() {
        User owner = createUser(2L);
        ApprovalRequest request = createRequest(10L, owner);
        when(approvalRequestRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(request));

        assertThrows(
                AccessDeniedException.class,
                () -> approvalRequestService.resubmitMyRequest(
                        10L, 1L, "Title", "Description", "Expense"));

        verify(approvalRequestRepository, never()).save(any(ApprovalRequest.class));
        verify(approvalAssignmentRepository, never()).save(any(ApprovalAssignment.class));
    }

    @Test
    void resubmitMyRequest_rejectsRequestNotInChangesRequestedStatus() {
        User employee = createUser(1L);
        ApprovalRequest request = createRequest(10L, employee);
        request.setStatus(RequestStatus.IN_REVIEW);
        when(approvalRequestRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(request));

        assertThrows(
                InvalidRequestStateException.class,
                () -> approvalRequestService.resubmitMyRequest(
                        10L, 1L, "Title", "Description", "Expense"));

        assertEquals(RequestStatus.IN_REVIEW, request.getStatus());
        verify(approvalAssignmentRepository, never()).save(any(ApprovalAssignment.class));
    }

    @Test
    void resubmitMyRequest_rejectsMissingManagerAssignment() {
        User employee = createUser(1L);
        User manager = createUser(2L);
        manager.setRole(UserRole.MANAGER);
        employee.setManager(manager);
        ApprovalRequest request = createRequest(10L, employee);
        request.setStatus(RequestStatus.CHANGES_REQUESTED);
        when(approvalRequestRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(request));

        assertThrows(
                InvalidRequestStateException.class,
                () -> approvalRequestService.resubmitMyRequest(
                        10L, 1L, "Title", "Description", "Expense"));

        assertEquals(RequestStatus.CHANGES_REQUESTED, request.getStatus());
        verify(approvalAssignmentRepository, never()).save(any(ApprovalAssignment.class));
    }

    @Test
    void resubmitMyRequest_rejectsInvalidManagerAssignment() {
        User employee = createUser(1L);
        User manager = createUser(2L);
        manager.setRole(UserRole.MANAGER);
        employee.setManager(manager);
        ApprovalRequest request = createRequest(10L, employee);
        request.setStatus(RequestStatus.CHANGES_REQUESTED);
        ApprovalAssignment assignment = new ApprovalAssignment(request, manager, 1, "Manager");
        assignment.setStatus(AssignmentStatus.PENDING);
        when(approvalAssignmentRepository.findByApprovalRequestIdAndStageNumberForUpdate(10L, 1))
                .thenReturn(Optional.of(assignment));
        when(approvalRequestRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(request));

        assertThrows(
                InvalidRequestStateException.class,
                () -> approvalRequestService.resubmitMyRequest(
                        10L, 1L, "Title", "Description", "Expense"));

        assertEquals(AssignmentStatus.PENDING, assignment.getStatus());
        assertEquals(RequestStatus.CHANGES_REQUESTED, request.getStatus());
        verify(approvalAssignmentRepository, never()).save(any(ApprovalAssignment.class));
    }

    @Test
    void resubmitMyRequest_rejectsInvalidFieldsBeforeLoadingEntities() {
        InvalidApprovalRequestException titleException = assertThrows(
                InvalidApprovalRequestException.class,
                () -> approvalRequestService.resubmitMyRequest(
                        10L, 1L, " ", "Description", "Expense"));
        assertThrows(
                InvalidApprovalRequestException.class,
                () -> approvalRequestService.resubmitMyRequest(
                        10L, 1L, "Title", null, "Expense"));
        assertThrows(
                InvalidApprovalRequestException.class,
                () -> approvalRequestService.resubmitMyRequest(
                        10L, 1L, "Title", "Description", " "));

        assertEquals(
                "Title is required and must not exceed 150 characters",
                titleException.getMessage());
        verify(approvalRequestRepository, never()).findByIdForUpdate(any());
        verify(approvalAssignmentRepository, never())
                .findByApprovalRequestIdAndStageNumberForUpdate(any(), any());
    }

    @Test
    void resubmitMyRequest_rejectsFieldsExceedingMaximumLength() {
        assertThrows(
                InvalidApprovalRequestException.class,
                () -> approvalRequestService.resubmitMyRequest(
                        10L, 1L, "x".repeat(151), "Description", "Expense"));
        assertThrows(
                InvalidApprovalRequestException.class,
                () -> approvalRequestService.resubmitMyRequest(
                        10L, 1L, "Title", "Description", "x".repeat(101)));
    }

    @Test
    void getMyRequestsByStatus_filtersRequestsForEmployee() {
        User employee = createUser(1L);
        ApprovalRequest submittedRequest = createRequest(10L, employee);
        submittedRequest.setStatus(RequestStatus.SUBMITTED);
        when(userRepository.findById(1L)).thenReturn(Optional.of(employee));
        when(approvalRequestRepository.findBySubmittedByAndStatus(
                employee,
                RequestStatus.SUBMITTED)).thenReturn(List.of(submittedRequest));

        List<ApprovalRequest> result = approvalRequestService.getMyRequestsByStatus(
                1L,
                RequestStatus.SUBMITTED);

        assertEquals(1, result.size());
        assertSame(submittedRequest, result.get(0));
    }

    @Test
    void getMyRequestsByStatus_throwsEntityNotFoundExceptionWhenEmployeeMissing() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        EntityNotFoundException exception = assertThrows(
                EntityNotFoundException.class,
                () -> approvalRequestService.getMyRequestsByStatus(
                        99L,
                        RequestStatus.DRAFT));

        assertEquals("User not found with id: 99", exception.getMessage());
    }

    private User createUser(Long id) {
        User user = new User(
                "Alice Smith",
                "alice@example.com",
                "hashed-password",
                UserRole.EMPLOYEE);
        user.setId(id);
        return user;
    }

    private ApprovalRequest createRequest(Long id, User employee) {
        ApprovalRequest request = new ApprovalRequest(
                "Purchase laptop",
                "Need a replacement laptop",
                "Expense",
                employee);
        request.setId(id);
        return request;
    }
}
