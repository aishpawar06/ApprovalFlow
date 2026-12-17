package com.approvalflow.approvalflow.dto;

import com.approvalflow.approvalflow.entity.ApprovalRequest;
import com.approvalflow.approvalflow.entity.RequestStatus;
import java.time.LocalDateTime;

/**
 * Response DTO exposing an approval request without the complete submitted-by user.
 */
public class ApprovalRequestResponse {

    private final Long id;
    private final String title;
    private final String description;
    private final String requestType;
    private final RequestStatus status;
    private final Long submittedById;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    public ApprovalRequestResponse(
            Long id,
            String title,
            String description,
            String requestType,
            RequestStatus status,
            Long submittedById,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.requestType = requestType;
        this.status = status;
        this.submittedById = submittedById;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static ApprovalRequestResponse from(ApprovalRequest request) {
        return new ApprovalRequestResponse(
                request.getId(),
                request.getTitle(),
                request.getDescription(),
                request.getRequestType(),
                request.getStatus(),
                request.getSubmittedBy().getId(),
                request.getCreatedAt(),
                request.getUpdatedAt());
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getRequestType() {
        return requestType;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public Long getSubmittedById() {
        return submittedById;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
