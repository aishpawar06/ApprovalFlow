
package com.approvalflow.approvalflow.controller;

import com.approvalflow.approvalflow.dto.ManagerAssignmentResponse;
import com.approvalflow.approvalflow.dto.AssignmentDecisionRequest;
import com.approvalflow.approvalflow.service.ManagerAssignmentService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/manager/assignments")
public class ManagerAssignmentController {

    private final ManagerAssignmentService managerAssignmentService;

    public ManagerAssignmentController(
            ManagerAssignmentService managerAssignmentService) {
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

    @PatchMapping("/{assignmentId}/decision")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<ManagerAssignmentResponse> reviewAssignment(
            @PathVariable Long assignmentId,
            @Valid @RequestBody AssignmentDecisionRequest decisionRequest,
            @AuthenticationPrincipal Jwt jwt) {

        String managerEmail = jwt.getSubject();

        ManagerAssignmentResponse response =
                managerAssignmentService.reviewAssignment(
                        assignmentId, managerEmail, decisionRequest);

        return ResponseEntity.ok(response);
    }
}
