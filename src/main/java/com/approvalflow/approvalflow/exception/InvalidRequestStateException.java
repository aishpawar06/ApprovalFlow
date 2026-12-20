package com.approvalflow.approvalflow.exception;

/**
 * Thrown when an approval request cannot transition from its current state.
 */
public class InvalidRequestStateException extends RuntimeException {

    public InvalidRequestStateException(String message) {
        super(message);
    }
}
