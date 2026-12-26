package com.approvalflow.approvalflow.service;

import com.approvalflow.approvalflow.dto.AuditLogResponse;
import com.approvalflow.approvalflow.entity.ApprovalAssignment;
import com.approvalflow.approvalflow.entity.ApprovalRequest;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records and provides authorized access to approval audit events.
 */
@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final ApprovalRequestRepository approvalRequestRepository;
    private final ApprovalAssignmentRepository approvalAssignmentRepository;
    private final UserRepository userRepository;

    public AuditLogService(
            AuditLogRepository auditLogRepository,
            ApprovalRequestRepository approvalRequestRepository,
            ApprovalAssignmentRepository approvalAssignmentRepository,
            UserRepository userRepository) {
        this.auditLogRepository = auditLogRepository;
        this.approvalRequestRepository = approvalRequestRepository;
        this.approvalAssignmentRepository = approvalAssignmentRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void record(
            User actor,
            ApprovalRequest approvalRequest,
            AuditAction action,
            RequestStatus previousStatus,
            RequestStatus newStatus) {
        auditLogRepository.save(new AuditLog(
                actor,
                action,
                approvalRequest,
                previousStatus,
                newStatus));
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> getRequestAuditHistory(
            Long requestId,
            String authenticatedEmail) {
        ApprovalRequest request = approvalRequestRepository.findById(requestId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Approval request not found with id: " + requestId));
        User actor = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new EntityNotFoundException(
                        "User not found with email: " + authenticatedEmail));

        authorizeHistoryAccess(actor, request);

        return auditLogRepository
                .findByApprovalRequest_IdOrderByCreatedAtAscIdAsc(requestId).stream()
                .map(AuditLogResponse::from)
                .toList();
    }

    private void authorizeHistoryAccess(User actor, ApprovalRequest request) {
        switch (actor.getRole()) {
            case EMPLOYEE -> {
                if (!actor.getId().equals(request.getSubmittedBy().getId())) {
                    throw new AccessDeniedException(
                            "You do not have access to this approval request's audit history");
                }
            }
            case MANAGER -> {
                boolean isCurrentManager = approvalAssignmentRepository
                        .findByApprovalRequest_IdAndStageNumber(request.getId(), 1)
                        .map(ApprovalAssignment::getAssignedTo)
                        .map(assignedManager -> actor.getId().equals(assignedManager.getId()))
                        .orElse(false);
                if (!isCurrentManager) {
                    throw new AccessDeniedException(
                            "You are not assigned to this approval request");
                }
            }
            case ADMIN -> {
                // Administrators may review any request's audit history.
            }
            case FINANCE -> {
                boolean isCurrentFinanceReviewer = approvalAssignmentRepository
                        .findByApprovalRequest_IdAndStageNumber(request.getId(), 2)
                        .map(ApprovalAssignment::getAssignedTo)
                        .map(assignedFinance -> actor.getId().equals(assignedFinance.getId()))
                        .orElse(false);
                if (!isCurrentFinanceReviewer) {
                    throw new AccessDeniedException(
                            "You are not assigned to this approval request");
                }
            }
        }
    }
}
