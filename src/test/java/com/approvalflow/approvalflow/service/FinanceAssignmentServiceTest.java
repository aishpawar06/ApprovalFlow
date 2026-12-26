
package com.approvalflow.approvalflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.approvalflow.approvalflow.dto.ManagerAssignmentResponse;
import com.approvalflow.approvalflow.entity.ApprovalAssignment;
import com.approvalflow.approvalflow.entity.ApprovalRequest;
import com.approvalflow.approvalflow.entity.AssignmentStatus;
import com.approvalflow.approvalflow.entity.RequestStatus;
import com.approvalflow.approvalflow.entity.User;
import com.approvalflow.approvalflow.entity.UserRole;
import com.approvalflow.approvalflow.repository.ApprovalAssignmentRepository;
import com.approvalflow.approvalflow.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class FinanceAssignmentServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ApprovalAssignmentRepository approvalAssignmentRepository;

    @InjectMocks
    private FinanceAssignmentService financeAssignmentService;

    @Test
    void getMyAssignments_returnsMappedStage2AssignmentsForFinanceUser() {
        User finance = createUser(3L, "Finance User", "finance@example.com", UserRole.FINANCE);
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        ApprovalRequest request = createRequest(employee);
        ApprovalAssignment assignment = createAssignment(request, finance, 2, "Finance Review");
        assignment.setAssignedAt(LocalDateTime.of(2026, 12, 13, 14, 0));

        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository.findByAssignedToAndStageNumber(finance, 2))
                .thenReturn(List.of(assignment));

        List<ManagerAssignmentResponse> result =
                financeAssignmentService.getMyAssignments("finance@example.com");

        assertEquals(1, result.size());
        assertEquals(20L, result.get(0).getAssignmentId());
        assertEquals(2, result.get(0).getStageNumber());
        assertEquals("Finance Review", result.get(0).getStageName());
        verify(approvalAssignmentRepository).findByAssignedToAndStageNumber(finance, 2);
    }

    @Test
    void getMyAssignments_queriesRepositoryUsingAuthenticatedFinanceUser() {
        User finance = createUser(3L, "Finance User", "finance@example.com", UserRole.FINANCE);

        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository.findByAssignedToAndStageNumber(finance, 2))
                .thenReturn(List.of());

        List<ManagerAssignmentResponse> result =
                financeAssignmentService.getMyAssignments("finance@example.com");

        assertTrue(result.isEmpty());
        verify(approvalAssignmentRepository).findByAssignedToAndStageNumber(finance, 2);
    }

    @Test
    void getMyAssignments_queriesRepositoryForStage2Assignments() {
        User finance = createUser(3L, "Finance User", "finance@example.com", UserRole.FINANCE);

        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository.findByAssignedToAndStageNumber(finance, 2))
                .thenReturn(List.of());

        List<ManagerAssignmentResponse> result =
                financeAssignmentService.getMyAssignments("finance@example.com");

        assertTrue(result.isEmpty());
        verify(approvalAssignmentRepository).findByAssignedToAndStageNumber(finance, 2);
    }

    @Test
    void getMyAssignments_returnsEmptyListWhenNoAssignmentsExist() {
        User finance = createUser(3L, "Finance User", "finance@example.com", UserRole.FINANCE);

        when(userRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(finance));
        when(approvalAssignmentRepository.findByAssignedToAndStageNumber(finance, 2))
                .thenReturn(List.of());

        assertTrue(financeAssignmentService
                .getMyAssignments("finance@example.com")
                .isEmpty());
    }

    @Test
    void getMyAssignments_throwsWhenFinanceEmailDoesNotExist() {
        when(userRepository.findByEmail("missing@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> financeAssignmentService.getMyAssignments("missing@example.com"));

        verifyNoInteractions(approvalAssignmentRepository);
    }

    @Test
    void getMyAssignments_throwsWhenUserIsNotFinance() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);

        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));

        assertThrows(AccessDeniedException.class,
                () -> financeAssignmentService.getMyAssignments("manager@example.com"));

        verifyNoInteractions(approvalAssignmentRepository);
    }

    private User createUser(Long id, String name, String email, UserRole role) {
        User user = new User(name, email, "hashed-password", role);
        user.setId(id);
        return user;
    }

    private ApprovalRequest createRequest(User employee) {
        ApprovalRequest request = new ApprovalRequest(
                "Purchase laptop",
                "Need a replacement laptop",
                "Expense",
                employee);
        request.setId(10L);
        request.setStatus(RequestStatus.SUBMITTED);
        return request;
    }

    private ApprovalAssignment createAssignment(
            ApprovalRequest request,
            User assignedTo,
            Integer stageNumber,
            String stageName) {
        ApprovalAssignment assignment = new ApprovalAssignment(
                request, assignedTo, stageNumber, stageName);
        assignment.setId(20L);
        assignment.setStatus(AssignmentStatus.PENDING);
        return assignment;
    }
}
