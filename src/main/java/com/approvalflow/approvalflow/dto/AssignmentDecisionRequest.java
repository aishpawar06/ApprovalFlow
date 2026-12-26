package com.approvalflow.approvalflow.dto;

import com.approvalflow.approvalflow.entity.AssignmentDecision;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class AssignmentDecisionRequest {

    @NotNull(message = "Decision is required")
    private AssignmentDecision decision;

    @Size(max = 1000, message = "Comments cannot exceed 1000 characters")
    private String comments;

    public AssignmentDecision getDecision() {
        return decision;
    }

    public void setDecision(AssignmentDecision decision) {
        this.decision = decision;
    }

    public String getComments() {
        return comments;
    }

    public void setComments(String comments) {
        this.comments = comments;
    }
}
