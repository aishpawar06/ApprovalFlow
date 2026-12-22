package com.approvalflow.approvalflow.dto;

import com.approvalflow.approvalflow.entity.ApprovalAssignment;
import com.approvalflow.approvalflow.entity.ApprovalRequest;
import com.approvalflow.approvalflow.entity.AssignmentStatus;
import com.approvalflow.approvalflow.entity.RequestStatus;
import com.approvalflow.approvalflow.entity.User;
import java.time.LocalDateTime;

/**
 * Response DTO for an approval assignment shown on the manager dashboard.
 */
public class ManagerAssignmentResponse {

    private final Long assignmentId;
    private final Long requestId;
    private final String requestTitle;
    private final String requestDescription;
    private final String requestType;
    private final String employeeName;
    private final String employeeEmail;
    private final RequestStatus requestStatus;
    private final Integer stageNumber;
    private final String stageName;
    private final AssignmentStatus assignmentStatus;
    private final LocalDateTime assignedAt;

    public ManagerAssignmentResponse(
            Long assignmentId,
            Long requestId,
            String requestTitle,
            String requestDescription,
            String requestType,
            String employeeName,
            String employeeEmail,
            RequestStatus requestStatus,
            Integer stageNumber,
            String stageName,
            AssignmentStatus assignmentStatus,
            LocalDateTime assignedAt) {
        this.assignmentId = assignmentId;
        this.requestId = requestId;
        this.requestTitle = requestTitle;
        this.requestDescription = requestDescription;
        this.requestType = requestType;
        this.employeeName = employeeName;
        this.employeeEmail = employeeEmail;
        this.requestStatus = requestStatus;
        this.stageNumber = stageNumber;
        this.stageName = stageName;
        this.assignmentStatus = assignmentStatus;
        this.assignedAt = assignedAt;
    }

    public static ManagerAssignmentResponse from(ApprovalAssignment assignment) {
        ApprovalRequest request = assignment.getApprovalRequest();
        User employee = request.getSubmittedBy();
        return new ManagerAssignmentResponse(
                assignment.getId(),
                request.getId(),
                request.getTitle(),
                request.getDescription(),
                request.getRequestType(),
                employee.getFullName(),
                employee.getEmail(),
                request.getStatus(),
                assignment.getStageNumber(),
                assignment.getStageName(),
                assignment.getStatus(),
                assignment.getAssignedAt());
    }

    public Long getAssignmentId() {
        return assignmentId;
    }

    public Long getRequestId() {
        return requestId;
    }

    public String getRequestTitle() {
        return requestTitle;
    }

    public String getRequestDescription() {
        return requestDescription;
    }

    public String getRequestType() {
        return requestType;
    }

    public String getEmployeeName() {
        return employeeName;
    }

    public String getEmployeeEmail() {
        return employeeEmail;
    }

    public RequestStatus getRequestStatus() {
        return requestStatus;
    }

    public Integer getStageNumber() {
        return stageNumber;
    }

    public String getStageName() {
        return stageName;
    }

    public AssignmentStatus getAssignmentStatus() {
        return assignmentStatus;
    }

    public LocalDateTime getAssignedAt() {
        return assignedAt;
    }
}
