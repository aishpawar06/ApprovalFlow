package com.approvalflow.approvalflow.repository;

import com.approvalflow.approvalflow.entity.ApprovalRequest;
import com.approvalflow.approvalflow.entity.RequestStatus;
import com.approvalflow.approvalflow.entity.User;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link ApprovalRequest} persistence and lookup operations.
 */
public interface ApprovalRequestRepository extends JpaRepository<ApprovalRequest, Long> {

    List<ApprovalRequest> findBySubmittedBy(User submittedBy);

    List<ApprovalRequest> findBySubmittedByAndStatus(User submittedBy, RequestStatus status);

    List<ApprovalRequest> findBySubmittedById(Long userId);
}
