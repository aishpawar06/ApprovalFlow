package com.approvalflow.approvalflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for editing and resubmitting an approval request.
 */
public class ResubmitApprovalRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 150, message = "Title must not exceed 150 characters")
    private String title;

    @NotBlank(message = "Description is required")
    private String description;

    @NotBlank(message = "Request type is required")
    @Size(max = 100, message = "Request type must not exceed 100 characters")
    private String requestType;

    public ResubmitApprovalRequest() {
    }

    public ResubmitApprovalRequest(String title, String description, String requestType) {
        this.title = title;
        this.description = description;
        this.requestType = requestType;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getRequestType() {
        return requestType;
    }

    public void setRequestType(String requestType) {
        this.requestType = requestType;
    }
}
