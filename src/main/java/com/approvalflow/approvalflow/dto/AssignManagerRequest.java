package com.approvalflow.approvalflow.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Request DTO for assigning a manager to an employee.
 */
public class AssignManagerRequest {

    @NotNull
    @Positive
    private Long managerId;

    public AssignManagerRequest() {
    }

    public Long getManagerId() {
        return managerId;
    }

    public void setManagerId(Long managerId) {
        this.managerId = managerId;
    }
}
