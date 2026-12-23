package com.approvalflow.approvalflow.exception;

/**
 * Thrown when approval request fields are invalid.
 */
public class InvalidApprovalRequestException extends RuntimeException {

    public InvalidApprovalRequestException(String message) {
        super(message);
    }
}
