package com.approvalflow.approvalflow.controller;

import com.approvalflow.approvalflow.dto.AssignFinanceReviewerRequest;
import com.approvalflow.approvalflow.dto.AssignManagerRequest;
import com.approvalflow.approvalflow.dto.UserResponse;
import com.approvalflow.approvalflow.entity.User;
import com.approvalflow.approvalflow.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for read-only user lookup endpoints.
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserResponse> getUserById(@PathVariable Long id) {
        User user = userService.getUserById(id);
        return ResponseEntity.ok(UserResponse.from(user));
    }

    @GetMapping("/email/{email}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserResponse> getUserByEmail(@PathVariable String email) {
        User user = userService.getUserByEmail(email);
        return ResponseEntity.ok(UserResponse.from(user));
    }

    @PutMapping("/{employeeId}/manager")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserResponse> assignManager(
            @PathVariable Long employeeId,
            @Valid @RequestBody AssignManagerRequest request) {
        User employee = userService.assignManager(employeeId, request.getManagerId());
        return ResponseEntity.ok(UserResponse.from(employee));
    }

    @PutMapping("/{employeeId}/finance-reviewer")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserResponse> assignFinanceReviewer(
            @PathVariable Long employeeId,
            @Valid @RequestBody AssignFinanceReviewerRequest request) {
        User employee = userService.assignFinanceReviewer(
                employeeId,
                request.getFinanceReviewerId());
        return ResponseEntity.ok(UserResponse.from(employee));
    }
}
