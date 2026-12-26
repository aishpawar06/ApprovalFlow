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
 * Service layer for finance assignment operations in ApprovalFlow.
 */
@Service
public class FinanceAssignmentService {

    private final UserRepository userRepository;
    private final ApprovalAssignmentRepository approvalAssignmentRepository;

    public FinanceAssignmentService(
            UserRepository userRepository,
            ApprovalAssignmentRepository approvalAssignmentRepository) {
        this.userRepository = userRepository;
        this.approvalAssignmentRepository = approvalAssignmentRepository;
    }

    @Transactional(readOnly = true)
    public List<ManagerAssignmentResponse> getMyAssignments(String financeEmail) {
        User finance = userRepository.findByEmail(financeEmail)
                .orElseThrow(() -> new EntityNotFoundException(
                        "User not found with email: " + financeEmail));

        if (finance.getRole() != UserRole.FINANCE) {
            throw new AccessDeniedException("User must have FINANCE role");
        }

        return approvalAssignmentRepository
                .findByAssignedToAndStageNumber(finance, 2)
                .stream()
                .map(ManagerAssignmentResponse::from)
                .toList();
    }
}
