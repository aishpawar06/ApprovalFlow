package com.approvalflow.approvalflow.repository;

import com.approvalflow.approvalflow.entity.ApprovalAssignment;
import com.approvalflow.approvalflow.entity.ApprovalRequest;
import com.approvalflow.approvalflow.entity.AssignmentStatus;
import com.approvalflow.approvalflow.entity.User;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for approval assignment persistence and lookup operations.
 */
public interface ApprovalAssignmentRepository extends JpaRepository<ApprovalAssignment, Long> {

    List<ApprovalAssignment> findByAssignedToAndStatus(
            User assignedTo,
            AssignmentStatus status);

    List<ApprovalAssignment> findByApprovalRequest(ApprovalRequest approvalRequest);
    List<ApprovalAssignment> findByAssignedTo(User assignedTo);

    Optional<ApprovalAssignment> findByApprovalRequest_IdAndStageNumber(
            Long approvalRequestId,
            Integer stageNumber);
}
