package com.approvalflow.approvalflow.service;

import com.approvalflow.approvalflow.dto.ManagerAssignmentResponse;
import com.approvalflow.approvalflow.entity.User;
import com.approvalflow.approvalflow.entity.UserRole;
import com.approvalflow.approvalflow.repository.ApprovalAssignmentRepository;
import com.approvalflow.approvalflow.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service layer for manager assignment operations in ApprovalFlow.
 */
@Service
public class ManagerAssignmentService {

    private final ApprovalAssignmentRepository approvalAssignmentRepository;
    private final UserRepository userRepository;

    public ManagerAssignmentService(
            ApprovalAssignmentRepository approvalAssignmentRepository,
            UserRepository userRepository) {
        this.approvalAssignmentRepository = approvalAssignmentRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<ManagerAssignmentResponse> getMyAssignments(String managerEmail) {
        User manager = userRepository.findByEmail(managerEmail)
                .orElseThrow(() -> new EntityNotFoundException(
                        "User not found with email: " + managerEmail));

        if (manager.getRole() != UserRole.MANAGER) {
            throw new AccessDeniedException("User must have MANAGER role");
        }

        return approvalAssignmentRepository.findByAssignedTo(manager).stream()
                .map(ManagerAssignmentResponse::from)
                .toList();
    }
}
