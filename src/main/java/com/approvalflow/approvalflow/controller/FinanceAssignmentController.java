package com.approvalflow.approvalflow.controller;

import com.approvalflow.approvalflow.dto.ManagerAssignmentResponse;
import com.approvalflow.approvalflow.service.FinanceAssignmentService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/finance/assignments")
public class FinanceAssignmentController {

    private final FinanceAssignmentService financeAssignmentService;

    public FinanceAssignmentController(
            FinanceAssignmentService financeAssignmentService) {
        this.financeAssignmentService = financeAssignmentService;
    }

    @GetMapping
    @PreAuthorize("hasRole('FINANCE')")
    public ResponseEntity<List<ManagerAssignmentResponse>> getMyAssignments(
            @AuthenticationPrincipal Jwt jwt) {

        String financeEmail = jwt.getSubject();
        List<ManagerAssignmentResponse> assignments =
                financeAssignmentService.getMyAssignments(financeEmail);

        return ResponseEntity.ok(assignments);
    }
}
