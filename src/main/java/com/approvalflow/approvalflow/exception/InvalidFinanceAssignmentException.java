package com.approvalflow.approvalflow.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown when a Finance reviewer cannot be assigned to an employee.
 */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class InvalidFinanceAssignmentException extends RuntimeException {

    public InvalidFinanceAssignmentException(String message) {
        super(message);
    }
}
