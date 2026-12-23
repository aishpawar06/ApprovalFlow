package com.approvalflow.approvalflow.service;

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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service layer for approval request operations in ApprovalFlow.
 */
@Service
public class ApprovalRequestService {

    private final ApprovalAssignmentRepository approvalAssignmentRepository;
    private final ApprovalRequestRepository approvalRequestRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    public ApprovalRequestService(
            ApprovalAssignmentRepository approvalAssignmentRepository,
            ApprovalRequestRepository approvalRequestRepository,
            UserRepository userRepository,
            AuditLogService auditLogService) {
        this.approvalAssignmentRepository = approvalAssignmentRepository;
        this.approvalRequestRepository = approvalRequestRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public ApprovalRequest createRequest(
            String title,
            String description,
            String requestType,
            Long employeeId) {
        User employee = findEmployee(employeeId);
        ApprovalRequest request = new ApprovalRequest(title, description, requestType, employee);
        ApprovalRequest savedRequest = approvalRequestRepository.save(request);
        auditLogService.record(
                employee,
                savedRequest,
                AuditAction.REQUEST_CREATED,
                null,
                savedRequest.getStatus());
        return savedRequest;
    }

    public List<ApprovalRequest> getMyRequests(Long employeeId) {
        User employee = findEmployee(employeeId);
        return approvalRequestRepository.findBySubmittedBy(employee);
    }

    public ApprovalRequest getMyRequestById(Long requestId, Long employeeId) {
        ApprovalRequest request = approvalRequestRepository.findById(requestId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Approval request not found with id: " + requestId));

        if (!employeeId.equals(request.getSubmittedBy().getId())) {
            throw new AccessDeniedException("You do not have access to this approval request");
        }

        return request;
    }

    @Transactional
    public ApprovalRequest submitMyRequest(Long requestId, Long employeeId) {
        ApprovalRequest request = approvalRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Approval request not found with id: " + requestId));

        if (!employeeId.equals(request.getSubmittedBy().getId())) {
            throw new AccessDeniedException("You do not have access to this approval request");
        }

        if (request.getStatus() != RequestStatus.DRAFT) {
            throw new InvalidRequestStateException(
                    "Only DRAFT approval requests can be submitted");
        }

        User manager = request.getSubmittedBy().getManager();
        if (manager == null) {
            throw new InvalidRequestStateException(
                    "A manager must be assigned before submitting this approval request");
        }

        ApprovalAssignment assignment = new ApprovalAssignment(
                request,
                manager,
                1,
                "Manager");
        approvalAssignmentRepository.save(assignment);

        RequestStatus previousStatus = request.getStatus();
        request.setStatus(RequestStatus.SUBMITTED);
        auditLogService.record(
                request.getSubmittedBy(),
                request,
                AuditAction.REQUEST_SUBMITTED,
                previousStatus,
                request.getStatus());
        return request;
    }

    @Transactional
    public ApprovalRequest resubmitMyRequest(
            Long requestId,
            Long employeeId,
            String title,
            String description,
            String requestType) {
        validateResubmissionFields(title, description, requestType);

        ApprovalAssignment assignment = approvalAssignmentRepository
                .findByApprovalRequestIdAndStageNumberForUpdate(requestId, 1)
                .orElse(null);
        ApprovalRequest request = approvalRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Approval request not found with id: " + requestId));

        if (!employeeId.equals(request.getSubmittedBy().getId())) {
            throw new AccessDeniedException("You do not have access to this approval request");
        }

        if (request.getStatus() != RequestStatus.CHANGES_REQUESTED) {
            throw new InvalidRequestStateException(
                    "Only CHANGES_REQUESTED approval requests can be resubmitted");
        }

        if (assignment == null
                || assignment.getStatus() != AssignmentStatus.CHANGES_REQUESTED) {
            throw new InvalidRequestStateException(
                    "A valid CHANGES_REQUESTED manager assignment is required");
        }

        User currentManager = request.getSubmittedBy().getManager();
        if (currentManager == null || currentManager.getRole() != UserRole.MANAGER) {
            throw new InvalidRequestStateException(
                    "A manager must be assigned before resubmitting this approval request");
        }

        RequestStatus previousStatus = request.getStatus();
        request.setTitle(title);
        request.setDescription(description);
        request.setRequestType(requestType);
        request.setStatus(RequestStatus.SUBMITTED);

        LocalDateTime resubmittedAt = LocalDateTime.now();
        assignment.setAssignedTo(currentManager);
        assignment.setStatus(AssignmentStatus.PENDING);
        assignment.setAssignedAt(resubmittedAt);
        assignment.setReviewedAt(null);
        auditLogService.record(
                request.getSubmittedBy(),
                request,
                AuditAction.EMPLOYEE_RESUBMITTED,
                previousStatus,
                request.getStatus());

        return request;
    }

    public List<ApprovalRequest> getMyRequestsByStatus(
            Long employeeId,
            RequestStatus status) {
        User employee = findEmployee(employeeId);
        return approvalRequestRepository.findBySubmittedByAndStatus(employee, status);
    }

    private User findEmployee(Long employeeId) {
        return userRepository.findById(employeeId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "User not found with id: " + employeeId));
    }

    private void validateResubmissionFields(
            String title,
            String description,
            String requestType) {
        if (title == null || title.isBlank() || title.length() > 150) {
            throw new InvalidApprovalRequestException(
                    "Title is required and must not exceed 150 characters");
        }
        if (description == null || description.isBlank()) {
            throw new InvalidApprovalRequestException("Description is required");
        }
        if (requestType == null || requestType.isBlank() || requestType.length() > 100) {
            throw new InvalidApprovalRequestException(
                    "Request type is required and must not exceed 100 characters");
        }
    }
}
