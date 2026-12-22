package com.approvalflow.approvalflow.controller;

import com.approvalflow.approvalflow.dto.ManagerAssignmentResponse;
import com.approvalflow.approvalflow.service.ManagerAssignmentService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for manager approval assignment operations.
 */
@RestController
@RequestMapping("/api/manager/assignments")
public class ManagerAssignmentController {

    private final ManagerAssignmentService managerAssignmentService;

    public ManagerAssignmentController(ManagerAssignmentService managerAssignmentService) {
        this.managerAssignmentService = managerAssignmentService;
    }

    @GetMapping
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<List<ManagerAssignmentResponse>> getMyAssignments(
            @AuthenticationPrincipal Jwt jwt) {
        String managerEmail = jwt.getSubject();
        List<ManagerAssignmentResponse> assignments =
                managerAssignmentService.getMyAssignments(managerEmail);
        return ResponseEntity.ok(assignments);
    }
}
