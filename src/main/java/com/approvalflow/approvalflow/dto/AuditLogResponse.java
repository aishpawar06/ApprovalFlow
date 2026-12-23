package com.approvalflow.approvalflow.dto;

import com.approvalflow.approvalflow.entity.AuditAction;
import com.approvalflow.approvalflow.entity.AuditLog;
import com.approvalflow.approvalflow.entity.RequestStatus;
import java.time.LocalDateTime;

/**
 * Response DTO for an approval request audit event.
 */
public class AuditLogResponse {

    private final Long id;
    private final Long actorId;
    private final AuditAction action;
    private final Long approvalRequestId;
    private final RequestStatus previousStatus;
    private final RequestStatus newStatus;
    private final LocalDateTime createdAt;

    public AuditLogResponse(
            Long id,
            Long actorId,
            AuditAction action,
            Long approvalRequestId,
            RequestStatus previousStatus,
            RequestStatus newStatus,
            LocalDateTime createdAt) {
        this.id = id;
        this.actorId = actorId;
        this.action = action;
        this.approvalRequestId = approvalRequestId;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.createdAt = createdAt;
    }

    public static AuditLogResponse from(AuditLog auditLog) {
        return new AuditLogResponse(
                auditLog.getId(),
                auditLog.getActor().getId(),
                auditLog.getAction(),
                auditLog.getApprovalRequest().getId(),
                auditLog.getPreviousStatus(),
                auditLog.getNewStatus(),
                auditLog.getCreatedAt());
    }

    public Long getId() {
        return id;
    }

    public Long getActorId() {
        return actorId;
    }

    public AuditAction getAction() {
        return action;
    }

    public Long getApprovalRequestId() {
        return approvalRequestId;
    }

    public RequestStatus getPreviousStatus() {
        return previousStatus;
    }

    public RequestStatus getNewStatus() {
        return newStatus;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
