package com.approvalflow.approvalflow.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown when a user cannot be assigned to an employee as their manager.
 */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class InvalidManagerAssignmentException extends RuntimeException {

    public InvalidManagerAssignmentException(String message) {
        super(message);
    }
}
