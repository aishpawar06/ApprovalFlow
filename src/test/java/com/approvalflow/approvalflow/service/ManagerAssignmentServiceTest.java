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
class ManagerAssignmentServiceTest {

    @Mock
    private ApprovalAssignmentRepository approvalAssignmentRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ManagerAssignmentService managerAssignmentService;

    @Test
    void getMyAssignments_returnsMappedAssignmentsForManager() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        ApprovalRequest request = new ApprovalRequest(
                "Purchase laptop",
                "Need a replacement laptop",
                "Expense",
                employee);
        request.setId(10L);
        request.setStatus(RequestStatus.IN_REVIEW);

        LocalDateTime assignedAt = LocalDateTime.of(2026, 1, 15, 10, 30);
        ApprovalAssignment assignment = new ApprovalAssignment(
                request,
                manager,
                1,
                "Manager Review");
        assignment.setId(20L);
        assignment.setStatus(AssignmentStatus.PENDING);
        assignment.setAssignedAt(assignedAt);

        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository.findByAssignedTo(manager))
                .thenReturn(List.of(assignment));

        List<ManagerAssignmentResponse> result =
                managerAssignmentService.getMyAssignments("manager@example.com");

        assertEquals(1, result.size());
        ManagerAssignmentResponse response = result.get(0);
        assertEquals(20L, response.getAssignmentId());
        assertEquals(10L, response.getRequestId());
        assertEquals("Purchase laptop", response.getRequestTitle());
        assertEquals("Need a replacement laptop", response.getRequestDescription());
        assertEquals("Expense", response.getRequestType());
        assertEquals("Alice Smith", response.getEmployeeName());
        assertEquals("alice@example.com", response.getEmployeeEmail());
        assertEquals(RequestStatus.IN_REVIEW, response.getRequestStatus());
        assertEquals(1, response.getStageNumber());
        assertEquals("Manager Review", response.getStageName());
        assertEquals(AssignmentStatus.PENDING, response.getAssignmentStatus());
        assertEquals(assignedAt, response.getAssignedAt());
        verify(userRepository).findByEmail("manager@example.com");
        verify(approvalAssignmentRepository).findByAssignedTo(manager);
    }

    @Test
    void getMyAssignments_returnsEmptyListWhenManagerHasNoAssignments() {
        User manager = createUser(2L, "Manager", "manager@example.com", UserRole.MANAGER);
        when(userRepository.findByEmail("manager@example.com"))
                .thenReturn(Optional.of(manager));
        when(approvalAssignmentRepository.findByAssignedTo(manager))
                .thenReturn(List.of());

        List<ManagerAssignmentResponse> result =
                managerAssignmentService.getMyAssignments("manager@example.com");

        assertTrue(result.isEmpty());
        verify(approvalAssignmentRepository).findByAssignedTo(manager);
    }

    @Test
    void getMyAssignments_throwsWhenManagerEmailDoesNotExist() {
        when(userRepository.findByEmail("missing@example.com"))
                .thenReturn(Optional.empty());

        EntityNotFoundException exception = assertThrows(
                EntityNotFoundException.class,
                () -> managerAssignmentService.getMyAssignments("missing@example.com"));

        assertEquals("User not found with email: missing@example.com", exception.getMessage());
        verifyNoInteractions(approvalAssignmentRepository);
    }

    @Test
    void getMyAssignments_throwsWhenUserIsNotManager() {
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        when(userRepository.findByEmail("alice@example.com"))
                .thenReturn(Optional.of(employee));

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> managerAssignmentService.getMyAssignments("alice@example.com"));

        assertEquals("User must have MANAGER role", exception.getMessage());
        verifyNoInteractions(approvalAssignmentRepository);
    }

    private User createUser(Long id, String name, String email, UserRole role) {
        User user = new User(name, email, "hashed-password", role);
        user.setId(id);
        return user;
    }
}
