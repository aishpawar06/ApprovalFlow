package com.approvalflow.approvalflow.service;

import com.approvalflow.approvalflow.dto.AssignmentDecisionRequest;
import com.approvalflow.approvalflow.dto.ManagerAssignmentResponse;
import com.approvalflow.approvalflow.entity.ApprovalAssignment;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service layer for finance assignment operations in ApprovalFlow.
 */
@Service
public class FinanceAssignmentService {

    private final UserRepository userRepository;
    private final ApprovalAssignmentRepository approvalAssignmentRepository;
    private final AuditLogService auditLogService;

    public FinanceAssignmentService(
            UserRepository userRepository,
            ApprovalAssignmentRepository approvalAssignmentRepository,
            AuditLogService auditLogService) {
        this.userRepository = userRepository;
        this.approvalAssignmentRepository = approvalAssignmentRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<ManagerAssignmentResponse> getMyAssignments(String financeEmail) {
        User finance = userRepository.findByEmail(financeEmail)
                .orElseThrow(() -> new EntityNotFoundException(
                        "User not found with email: " + financeEmail));

        if (finance.getRole() != UserRole.FINANCE) {
            throw new AccessDeniedException("User must have FINANCE role");
        }

        return approvalAssignmentRepository
                .findByAssignedToAndStageNumber(finance, 2)
                .stream()
                .map(ManagerAssignmentResponse::from)
                .toList();
    }

    @Transactional
    public ManagerAssignmentResponse reviewAssignment(
            Long assignmentId,
            String financeEmail,
            AssignmentDecisionRequest decisionRequest) {

        User finance = userRepository.findByEmail(financeEmail)
                .orElseThrow(() -> new EntityNotFoundException(
                        "User not found with email: " + financeEmail));

        if (finance.getRole() != UserRole.FINANCE) {
            throw new AccessDeniedException("User must have FINANCE role");
        }

        ApprovalAssignment assignment = approvalAssignmentRepository
                .findByIdForUpdate(assignmentId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Approval assignment not found with id: " + assignmentId));

        if (!finance.getId().equals(assignment.getAssignedTo().getId())) {
            throw new AccessDeniedException(
                    "You are not authorized to review this assignment");
        }

        if (!Integer.valueOf(2).equals(assignment.getStageNumber())) {
            throw new InvalidRequestStateException(
                    "Only stage 2 Finance assignments can be reviewed");
        }

        if (assignment.getStatus() != AssignmentStatus.PENDING) {
            throw new InvalidRequestStateException(
                    "Only PENDING assignments can be reviewed");
        }

        if (assignment.getApprovalRequest().getStatus() != RequestStatus.IN_REVIEW) {
            throw new InvalidRequestStateException(
                    "Only IN_REVIEW approval requests can be reviewed");
        }

        if (decisionRequest == null || decisionRequest.getDecision() == null) {
            throw new InvalidRequestStateException("Decision is required");
        }

        AssignmentDecision decision = decisionRequest.getDecision();
        if (decision == AssignmentDecision.CHANGES_REQUESTED) {
            throw new InvalidRequestStateException(
                    "Finance reviewers cannot request changes");
        }

        String comments = decisionRequest.getComments();
        if (decision == AssignmentDecision.REJECTED
                && (comments == null || comments.isBlank())) {
            throw new InvalidRequestStateException(
                    "Comments are required for rejection");
        }
        if (comments != null) {
            comments = comments.trim();
            if (comments.isEmpty()) {
                comments = null;
            }
        }

        RequestStatus previousStatus = assignment.getApprovalRequest().getStatus();
        RequestStatus newStatus;
        AuditAction auditAction;
        if (decision == AssignmentDecision.APPROVED) {
            assignment.setStatus(AssignmentStatus.APPROVED);
            newStatus = RequestStatus.APPROVED;
            auditAction = AuditAction.FINANCE_APPROVED;
        } else {
            assignment.setStatus(AssignmentStatus.REJECTED);
            newStatus = RequestStatus.REJECTED;
            auditAction = AuditAction.FINANCE_REJECTED;
        }

        assignment.getApprovalRequest().setStatus(newStatus);
        assignment.setComments(comments);
        assignment.setReviewedAt(LocalDateTime.now());

        auditLogService.record(
                finance,
                assignment.getApprovalRequest(),
                auditAction,
                previousStatus,
                newStatus);

        return ManagerAssignmentResponse.from(assignment);
    }
}
