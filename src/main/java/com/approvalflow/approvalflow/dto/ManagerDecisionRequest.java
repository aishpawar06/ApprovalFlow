package com.approvalflow.approvalflow.dto;

import com.approvalflow.approvalflow.entity.ManagerDecision;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class ManagerDecisionRequest {

    @NotNull(message = "Decision is required")
    private ManagerDecision decision;

    @Size(max = 1000, message = "Comments cannot exceed 1000 characters")
    private String comments;

    public ManagerDecision getDecision() {
        return decision;
    }

    public void setDecision(ManagerDecision decision) {
        this.decision = decision;
    }

    public String getComments() {
        return comments;
    }

    public void setComments(String comments) {
        this.comments = comments;
    }
}