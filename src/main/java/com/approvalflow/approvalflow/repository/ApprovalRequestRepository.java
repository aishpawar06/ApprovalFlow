package com.approvalflow.approvalflow.repository;

import com.approvalflow.approvalflow.entity.ApprovalRequest;
import com.approvalflow.approvalflow.entity.RequestStatus;
import com.approvalflow.approvalflow.entity.User;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data JPA repository for {@link ApprovalRequest} persistence and lookup operations.
 */
public interface ApprovalRequestRepository extends JpaRepository<ApprovalRequest, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT request FROM ApprovalRequest request WHERE request.id = :requestId")
    Optional<ApprovalRequest> findByIdForUpdate(@Param("requestId") Long requestId);

    List<ApprovalRequest> findBySubmittedBy(User submittedBy);

    List<ApprovalRequest> findBySubmittedByAndStatus(User submittedBy, RequestStatus status);

    List<ApprovalRequest> findBySubmittedById(Long userId);
}
