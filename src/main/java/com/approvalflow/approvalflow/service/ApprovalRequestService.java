package com.approvalflow.approvalflow.service;

import com.approvalflow.approvalflow.entity.ApprovalRequest;
import com.approvalflow.approvalflow.entity.ApprovalAssignment;
import com.approvalflow.approvalflow.entity.RequestStatus;
import com.approvalflow.approvalflow.entity.User;
import com.approvalflow.approvalflow.exception.InvalidRequestStateException;
import com.approvalflow.approvalflow.repository.ApprovalAssignmentRepository;
import com.approvalflow.approvalflow.repository.ApprovalRequestRepository;
import com.approvalflow.approvalflow.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service layer for approval request operations in ApprovalFlow.
 */
@Service
public class ApprovalRequestService {

    private final ApprovalAssignmentRepository approvalAssignmentRepository;
    private final ApprovalRequestRepository approvalRequestRepository;
    private final UserRepository userRepository;

    public ApprovalRequestService(
            ApprovalAssignmentRepository approvalAssignmentRepository,
            ApprovalRequestRepository approvalRequestRepository,
            UserRepository userRepository) {
        this.approvalAssignmentRepository = approvalAssignmentRepository;
        this.approvalRequestRepository = approvalRequestRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public ApprovalRequest createRequest(
            String title,
            String description,
            String requestType,
            Long employeeId) {
        User employee = findEmployee(employeeId);
        ApprovalRequest request = new ApprovalRequest(title, description, requestType, employee);
        return approvalRequestRepository.save(request);
    }

    public List<ApprovalRequest> getMyRequests(Long employeeId) {
        User employee = findEmployee(employeeId);
        return approvalRequestRepository.findBySubmittedBy(employee);
    }

    public ApprovalRequest getMyRequestById(Long requestId, Long employeeId) {
        ApprovalRequest request = approvalRequestRepository.findById(requestId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Approval request not found with id: " + requestId));

        if (!employeeId.equals(request.getSubmittedBy().getId())) {
            throw new AccessDeniedException("You do not have access to this approval request");
        }

        return request;
    }

    @Transactional
    public ApprovalRequest submitMyRequest(Long requestId, Long employeeId) {
        ApprovalRequest request = approvalRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Approval request not found with id: " + requestId));

        if (!employeeId.equals(request.getSubmittedBy().getId())) {
            throw new AccessDeniedException("You do not have access to this approval request");
        }

        if (request.getStatus() != RequestStatus.DRAFT) {
            throw new InvalidRequestStateException(
                    "Only DRAFT approval requests can be submitted");
        }

        User manager = request.getSubmittedBy().getManager();
        if (manager == null) {
            throw new InvalidRequestStateException(
                    "A manager must be assigned before submitting this approval request");
        }

        ApprovalAssignment assignment = new ApprovalAssignment(
                request,
                manager,
                1,
                "Manager");
        approvalAssignmentRepository.save(assignment);

        request.setStatus(RequestStatus.SUBMITTED);
        return request;
    }

    public List<ApprovalRequest> getMyRequestsByStatus(
            Long employeeId,
            RequestStatus status) {
        User employee = findEmployee(employeeId);
        return approvalRequestRepository.findBySubmittedByAndStatus(employee, status);
    }

    private User findEmployee(Long employeeId) {
        return userRepository.findById(employeeId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "User not found with id: " + employeeId));
    }
}
