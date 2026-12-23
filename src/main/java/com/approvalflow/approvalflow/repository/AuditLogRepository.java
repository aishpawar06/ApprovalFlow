package com.approvalflow.approvalflow.repository;

import com.approvalflow.approvalflow.entity.AuditLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository for immutable approval audit events.
 */
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    List<AuditLog> findByApprovalRequest_IdOrderByCreatedAtAscIdAsc(Long approvalRequestId);
}
