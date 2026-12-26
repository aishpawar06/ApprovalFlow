package com.approvalflow.approvalflow.controller;

import com.approvalflow.approvalflow.dto.ApprovalRequestResponse;
import com.approvalflow.approvalflow.dto.AuditLogResponse;
import com.approvalflow.approvalflow.dto.CreateApprovalRequest;
import com.approvalflow.approvalflow.dto.ResubmitApprovalRequest;
import com.approvalflow.approvalflow.entity.ApprovalRequest;
import com.approvalflow.approvalflow.entity.RequestStatus;
import com.approvalflow.approvalflow.entity.User;
import com.approvalflow.approvalflow.service.ApprovalRequestService;
import com.approvalflow.approvalflow.service.AuditLogService;
import com.approvalflow.approvalflow.service.UserService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for employee approval request operations.
 */
@RestController
@RequestMapping("/api/requests")
public class ApprovalRequestController {

    private final ApprovalRequestService approvalRequestService;
    private final AuditLogService auditLogService;
    private final UserService userService;

    public ApprovalRequestController(
            ApprovalRequestService approvalRequestService,
            AuditLogService auditLogService,
            UserService userService) {
        this.approvalRequestService = approvalRequestService;
        this.auditLogService = auditLogService;
        this.userService = userService;
    }

    @PostMapping
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<ApprovalRequestResponse> createRequest(
            @Valid @RequestBody CreateApprovalRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        User employee = userService.getUserByEmail(jwt.getSubject());
        ApprovalRequest created = approvalRequestService.createRequest(
                request.getTitle(),
                request.getDescription(),
                request.getRequestType(),
                employee.getId());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApprovalRequestResponse.from(created));
    }

    @GetMapping
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<List<ApprovalRequestResponse>> getMyRequests(
            @RequestParam(required = false) RequestStatus status,
            @AuthenticationPrincipal Jwt jwt) {
        User employee = userService.getUserByEmail(jwt.getSubject());
        List<ApprovalRequest> requests = status == null
                ? approvalRequestService.getMyRequests(employee.getId())
                : approvalRequestService.getMyRequestsByStatus(employee.getId(), status);

        return ResponseEntity.ok(requests.stream()
                .map(ApprovalRequestResponse::from)
                .toList());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<ApprovalRequestResponse> getMyRequestById(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        User employee = userService.getUserByEmail(jwt.getSubject());
        ApprovalRequest request = approvalRequestService.getMyRequestById(
                id,
                employee.getId());
        return ResponseEntity.ok(ApprovalRequestResponse.from(request));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<ApprovalRequestResponse> submitMyRequest(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        User employee = userService.getUserByEmail(jwt.getSubject());
        ApprovalRequest submitted = approvalRequestService.submitMyRequest(
                id,
                employee.getId());
        return ResponseEntity.ok(ApprovalRequestResponse.from(submitted));
    }

    @PutMapping("/{id}/resubmit")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<ApprovalRequestResponse> resubmitMyRequest(
            @PathVariable Long id,
            @Valid @RequestBody ResubmitApprovalRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        User employee = userService.getUserByEmail(jwt.getSubject());
        ApprovalRequest resubmitted = approvalRequestService.resubmitMyRequest(
                id,
                employee.getId(),
                request.getTitle(),
                request.getDescription(),
                request.getRequestType());
        return ResponseEntity.ok(ApprovalRequestResponse.from(resubmitted));
    }

    @GetMapping("/{requestId}/audit-logs")
    @PreAuthorize("hasAnyRole('EMPLOYEE', 'MANAGER', 'ADMIN', 'FINANCE')")
    public ResponseEntity<List<AuditLogResponse>> getRequestAuditHistory(
            @PathVariable Long requestId,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(auditLogService.getRequestAuditHistory(
                requestId,
                jwt.getSubject()));
    }
}
