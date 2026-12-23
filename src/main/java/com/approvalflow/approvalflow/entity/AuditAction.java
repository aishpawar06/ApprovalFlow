package com.approvalflow.approvalflow.entity;

public enum AuditAction {
    REQUEST_CREATED,
    REQUEST_SUBMITTED,
    MANAGER_APPROVED,
    MANAGER_REJECTED,
    MANAGER_CHANGES_REQUESTED,
    EMPLOYEE_RESUBMITTED
}
