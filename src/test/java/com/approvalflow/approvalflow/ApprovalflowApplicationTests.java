package com.approvalflow.approvalflow;

import com.approvalflow.approvalflow.repository.ApprovalAssignmentRepository;
import com.approvalflow.approvalflow.repository.ApprovalRequestRepository;
import com.approvalflow.approvalflow.repository.AuditLogRepository;
import com.approvalflow.approvalflow.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = {
		"spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
				+ "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration,"
				+ "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration",
		"app.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
})
class ApprovalflowApplicationTests {

	@MockitoBean
	private UserRepository userRepository;

	@MockitoBean
	private ApprovalRequestRepository approvalRequestRepository;

	@MockitoBean
	private ApprovalAssignmentRepository approvalAssignmentRepository;

	@MockitoBean
	private AuditLogRepository auditLogRepository;

	@Test
	void contextLoads() {
	}

}
