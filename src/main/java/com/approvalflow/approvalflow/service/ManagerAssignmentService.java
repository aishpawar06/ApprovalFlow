
package com.approvalflow.approvalflow.service;

import com.approvalflow.approvalflow.dto.ManagerAssignmentResponse;
import com.approvalflow.approvalflow.dto.ManagerDecisionRequest;
import com.approvalflow.approvalflow.entity.ApprovalAssignment;
import com.approvalflow.approvalflow.entity.AssignmentStatus;
import com.approvalflow.approvalflow.entity.AuditAction;
import com.approvalflow.approvalflow.entity.ManagerDecision;
import com.approvalflow.approvalflow.entity.RequestStatus;
import com.approvalflow.approvalflow.entity.User;
import com.approvalflow.approvalflow.entity.UserRole;
import com.approvalflow.approvalflow.exception.InvalidRequestStateException;
import com.approvalflow.approvalflow.repository.ApprovalAssignmentRepository;
import com.approvalflow.approvalflow.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service layer for manager assignment operations in ApprovalFlow.
 */
@Service
public class ManagerAssignmentService {

    private final ApprovalAssignmentRepository approvalAssignmentRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    public ManagerAssignmentService(
            ApprovalAssignmentRepository approvalAssignmentRepository,
            UserRepository userRepository,
            AuditLogService auditLogService) {
        this.approvalAssignmentRepository = approvalAssignmentRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<ManagerAssignmentResponse> getMyAssignments(String managerEmail) {
        User manager = userRepository.findByEmail(managerEmail)
                .orElseThrow(() -> new EntityNotFoundException(
                        "User not found with email: " + managerEmail));

        if (manager.getRole() != UserRole.MANAGER) {
            throw new AccessDeniedException("User must have MANAGER role");
        }

        return approvalAssignmentRepository.findByAssignedTo(manager).stream()
                .map(ManagerAssignmentResponse::from)
                .toList();
    }

    @Transactional
    public ManagerAssignmentResponse reviewAssignment(
            Long assignmentId,
            String managerEmail,
            ManagerDecisionRequest decisionRequest) {

        User manager = userRepository.findByEmail(managerEmail)
                .orElseThrow(() -> new EntityNotFoundException(
                        "User not found with email: " + managerEmail));

        if (manager.getRole() != UserRole.MANAGER) {
            throw new AccessDeniedException("User must have MANAGER role");
        }

        ApprovalAssignment assignment = approvalAssignmentRepository
                .findByIdForUpdate(assignmentId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Approval assignment not found with id: " + assignmentId));

        if (!manager.getId().equals(assignment.getAssignedTo().getId())) {
            throw new AccessDeniedException(
                    "You are not authorized to review this assignment");
        }

        if (assignment.getStatus() != AssignmentStatus.PENDING) {
            throw new InvalidRequestStateException(
                    "Only PENDING assignments can be reviewed");
        }

        if (assignment.getApprovalRequest().getStatus() != RequestStatus.SUBMITTED) {
            throw new InvalidRequestStateException(
                    "Only SUBMITTED approval requests can be reviewed");
        }

        ManagerDecision decision = decisionRequest.getDecision();
        String comments = decisionRequest.getComments();

        if (decision == ManagerDecision.REJECTED
                || decision == ManagerDecision.CHANGES_REQUESTED) {
            if (comments == null || comments.isBlank()) {
                throw new InvalidRequestStateException(
                        "Comments are required for rejection or change requests");
            }
        }

        if (comments != null) {
            comments = comments.trim();
            if (comments.isEmpty()) {
                comments = null;
            }
        }

        RequestStatus previousStatus = assignment.getApprovalRequest().getStatus();
        switch (decision) {
            case APPROVED -> {
                User employee = assignment.getApprovalRequest().getSubmittedBy();
                User financeReviewer = employee.getFinanceReviewer();
                if (financeReviewer == null) {
                    throw new InvalidRequestStateException(
                            "A Finance reviewer must be assigned before Manager approval");
                }
                if (!Boolean.TRUE.equals(financeReviewer.getActive())) {
                    throw new InvalidRequestStateException(
                            "The assigned Finance reviewer must be active");
                }
                if (financeReviewer.getRole() != UserRole.FINANCE) {
                    throw new InvalidRequestStateException(
                            "The assigned reviewer must have FINANCE role");
                }

                assignment.setStatus(AssignmentStatus.APPROVED);
                assignment.getApprovalRequest().setStatus(RequestStatus.IN_REVIEW);
                approvalAssignmentRepository.save(new ApprovalAssignment(
                        assignment.getApprovalRequest(),
                        financeReviewer,
                        2,
                        "Finance Review"));
            }
            case REJECTED -> {
                assignment.setStatus(AssignmentStatus.REJECTED);
                assignment.getApprovalRequest().setStatus(RequestStatus.REJECTED);
            }
            case CHANGES_REQUESTED -> {
                assignment.setStatus(AssignmentStatus.CHANGES_REQUESTED);
                assignment.getApprovalRequest().setStatus(RequestStatus.CHANGES_REQUESTED);
            }
        }

        assignment.setComments(comments);
        assignment.setReviewedAt(LocalDateTime.now());

        AuditAction auditAction = switch (decision) {
            case APPROVED -> AuditAction.MANAGER_APPROVED;
            case REJECTED -> AuditAction.MANAGER_REJECTED;
            case CHANGES_REQUESTED -> AuditAction.MANAGER_CHANGES_REQUESTED;
        };
        auditLogService.record(
                manager,
                assignment.getApprovalRequest(),
                auditAction,
                previousStatus,
                assignment.getApprovalRequest().getStatus());

        return ManagerAssignmentResponse.from(assignment);
    }
}
