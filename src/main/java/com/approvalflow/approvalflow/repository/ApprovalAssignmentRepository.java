package com.approvalflow.approvalflow.repository;

import com.approvalflow.approvalflow.entity.ApprovalAssignment;
import com.approvalflow.approvalflow.entity.ApprovalRequest;
import com.approvalflow.approvalflow.entity.AssignmentStatus;
import com.approvalflow.approvalflow.entity.User;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data JPA repository for approval assignment persistence and lookup operations.
 */
public interface ApprovalAssignmentRepository extends JpaRepository<ApprovalAssignment, Long> {

    List<ApprovalAssignment> findByAssignedToAndStatus(
            User assignedTo,
            AssignmentStatus status);

    List<ApprovalAssignment> findByApprovalRequest(ApprovalRequest approvalRequest);

    boolean existsByApprovalRequest_IdAndAssignedTo_Id(
            Long approvalRequestId,
            Long assignedToId);

    List<ApprovalAssignment> findByAssignedTo(User assignedTo);

    List<ApprovalAssignment> findByAssignedToAndStageNumber(
            User assignedTo,
            Integer stageNumber);

    Optional<ApprovalAssignment> findByApprovalRequest_IdAndStageNumber(
            Long approvalRequestId,
            Integer stageNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT assignment
            FROM ApprovalAssignment assignment
            WHERE assignment.approvalRequest.id = :requestId
              AND assignment.stageNumber = :stageNumber
            """)
    Optional<ApprovalAssignment> findByApprovalRequestIdAndStageNumberForUpdate(
            @Param("requestId") Long requestId,
            @Param("stageNumber") Integer stageNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT assignment FROM ApprovalAssignment assignment WHERE assignment.id = :assignmentId")
    Optional<ApprovalAssignment> findByIdForUpdate(
            @Param("assignmentId") Long assignmentId);
}
