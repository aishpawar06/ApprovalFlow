package com.approvalflow.approvalflow.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Request DTO for assigning a Finance reviewer to an employee.
 */
public class AssignFinanceReviewerRequest {

    @NotNull
    @Positive
    private Long financeReviewerId;

    public AssignFinanceReviewerRequest() {
    }

    public Long getFinanceReviewerId() {
        return financeReviewerId;
    }

    public void setFinanceReviewerId(Long financeReviewerId) {
        this.financeReviewerId = financeReviewerId;
    }
}
