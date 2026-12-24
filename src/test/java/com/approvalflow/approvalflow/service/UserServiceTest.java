package com.approvalflow.approvalflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.approvalflow.approvalflow.dto.UserRegistrationRequest;
import com.approvalflow.approvalflow.dto.UserResponse;
import com.approvalflow.approvalflow.entity.User;
import com.approvalflow.approvalflow.entity.UserRole;
import com.approvalflow.approvalflow.exception.DuplicateEmailException;
import com.approvalflow.approvalflow.exception.InvalidFinanceAssignmentException;
import com.approvalflow.approvalflow.exception.InvalidManagerAssignmentException;
import com.approvalflow.approvalflow.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Spy
    private PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @InjectMocks
    private UserService userService;

    @Test
    void getUserById_returnsUserWhenFound() {
        User user = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        User result = userService.getUserById(1L);

        assertSame(user, result);
        assertEquals(1L, result.getId());
        assertEquals("alice@example.com", result.getEmail());
    }

    @Test
    void getUserById_throwsEntityNotFoundExceptionWhenNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        EntityNotFoundException exception = assertThrows(
                EntityNotFoundException.class,
                () -> userService.getUserById(99L)
        );

        assertEquals("User not found with id: 99", exception.getMessage());
    }

    @Test
    void getUserByEmail_returnsUserWhenFound() {
        User user = createUser(2L, "Bob Jones", "bob@example.com", UserRole.MANAGER);
        when(userRepository.findByEmail("bob@example.com")).thenReturn(Optional.of(user));

        User result = userService.getUserByEmail("bob@example.com");

        assertSame(user, result);
        assertEquals("bob@example.com", result.getEmail());
        assertEquals(UserRole.MANAGER, result.getRole());
    }

    @Test
    void getUserByEmail_throwsEntityNotFoundExceptionWhenNotFound() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        EntityNotFoundException exception = assertThrows(
                EntityNotFoundException.class,
                () -> userService.getUserByEmail("missing@example.com")
        );

        assertEquals("User not found with email: missing@example.com", exception.getMessage());
    }

    @Test
    void assignManager_savesEmployeeWithManager() {
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        User manager = createUser(2L, "Bob Jones", "bob@example.com", UserRole.MANAGER);
        when(userRepository.findById(1L)).thenReturn(Optional.of(employee));
        when(userRepository.findById(2L)).thenReturn(Optional.of(manager));
        when(userRepository.save(employee)).thenReturn(employee);

        User result = userService.assignManager(1L, 2L);

        assertSame(employee, result);
        assertSame(manager, result.getManager());
        assertEquals(UserRole.EMPLOYEE, employee.getRole());
        assertEquals(UserRole.MANAGER, manager.getRole());
        verify(userRepository).save(employee);
    }

    @Test
    void assignManager_rejectsEmployeeWithNonEmployeeRole() {
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.ADMIN);
        User manager = createUser(2L, "Bob Jones", "bob@example.com", UserRole.MANAGER);

        assertInvalidAssignment(employee, manager);
    }

    @Test
    void assignManager_rejectsInactiveEmployee() {
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        employee.setActive(false);
        User manager = createUser(2L, "Bob Jones", "bob@example.com", UserRole.MANAGER);

        assertInvalidAssignment(employee, manager);
    }

    @Test
    void assignManager_rejectsManagerWithNonManagerRole() {
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        User manager = createUser(2L, "Bob Jones", "bob@example.com", UserRole.FINANCE);

        assertInvalidAssignment(employee, manager);
    }

    @Test
    void assignManager_rejectsInactiveManager() {
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        User manager = createUser(2L, "Bob Jones", "bob@example.com", UserRole.MANAGER);
        manager.setActive(false);

        assertInvalidAssignment(employee, manager);
    }

    @Test
    void assignManager_rejectsSelfAssignment() {
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);

        assertInvalidAssignment(employee, employee);
    }

    @Test
    void assignManager_throwsEntityNotFoundExceptionWhenEmployeeIsMissing() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        EntityNotFoundException exception = assertThrows(
                EntityNotFoundException.class,
                () -> userService.assignManager(99L, 2L));

        assertEquals("Employee not found with id: 99", exception.getMessage());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void assignManager_throwsEntityNotFoundExceptionWhenManagerIsMissing() {
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        when(userRepository.findById(1L)).thenReturn(Optional.of(employee));
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        EntityNotFoundException exception = assertThrows(
                EntityNotFoundException.class,
                () -> userService.assignManager(1L, 99L));

        assertEquals("Manager not found with id: 99", exception.getMessage());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void assignFinanceReviewer_savesEmployeeWithFinanceReviewer() {
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        User financeReviewer = createUser(3L, "Casey Finance", "casey@example.com", UserRole.FINANCE);
        when(userRepository.findById(1L)).thenReturn(Optional.of(employee));
        when(userRepository.findById(3L)).thenReturn(Optional.of(financeReviewer));
        when(userRepository.save(employee)).thenReturn(employee);

        User result = userService.assignFinanceReviewer(1L, 3L);

        assertSame(employee, result);
        assertSame(financeReviewer, result.getFinanceReviewer());
        assertEquals(UserRole.EMPLOYEE, employee.getRole());
        assertEquals(UserRole.FINANCE, financeReviewer.getRole());
        verify(userRepository).save(employee);
    }

    @Test
    void assignFinanceReviewer_allowsReassignment() {
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        User previousReviewer = createUser(3L, "Previous Finance", "previous@example.com", UserRole.FINANCE);
        User newReviewer = createUser(4L, "New Finance", "new@example.com", UserRole.FINANCE);
        employee.setFinanceReviewer(previousReviewer);
        when(userRepository.findById(1L)).thenReturn(Optional.of(employee));
        when(userRepository.findById(4L)).thenReturn(Optional.of(newReviewer));
        when(userRepository.save(employee)).thenReturn(employee);

        User result = userService.assignFinanceReviewer(1L, 4L);

        assertSame(employee, result);
        assertSame(newReviewer, result.getFinanceReviewer());
        verify(userRepository).save(employee);
    }

    @Test
    void assignFinanceReviewer_invalidReassignmentPreservesExistingReviewer() {
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        User existingReviewer = createUser(
                3L, "Existing Finance", "existing@example.com", UserRole.FINANCE);
        User inactiveReviewer = createUser(
                4L, "Inactive Finance", "inactive@example.com", UserRole.FINANCE);
        inactiveReviewer.setActive(false);
        employee.setFinanceReviewer(existingReviewer);
        when(userRepository.findById(1L)).thenReturn(Optional.of(employee));
        when(userRepository.findById(4L)).thenReturn(Optional.of(inactiveReviewer));

        assertThrows(
                InvalidFinanceAssignmentException.class,
                () -> userService.assignFinanceReviewer(1L, 4L));

        assertSame(existingReviewer, employee.getFinanceReviewer());
        verify(userRepository, never()).save(employee);
    }

    @Test
    void assignFinanceReviewer_rejectsEmployeeWithNonEmployeeRole() {
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.ADMIN);
        User reviewer = createUser(3L, "Casey Finance", "casey@example.com", UserRole.FINANCE);

        assertInvalidFinanceAssignment(employee, reviewer);
    }

    @Test
    void assignFinanceReviewer_rejectsInactiveEmployee() {
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        employee.setActive(false);
        User reviewer = createUser(3L, "Casey Finance", "casey@example.com", UserRole.FINANCE);

        assertInvalidFinanceAssignment(employee, reviewer);
    }

    @Test
    void assignFinanceReviewer_rejectsReviewerWithNonFinanceRole() {
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        User reviewer = createUser(3L, "Casey Manager", "casey@example.com", UserRole.MANAGER);

        assertInvalidFinanceAssignment(employee, reviewer);
    }

    @Test
    void assignFinanceReviewer_rejectsInactiveReviewer() {
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        User reviewer = createUser(3L, "Casey Finance", "casey@example.com", UserRole.FINANCE);
        reviewer.setActive(false);

        assertInvalidFinanceAssignment(employee, reviewer);
    }

    @Test
    void assignFinanceReviewer_rejectsSelfAssignment() {
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);

        assertInvalidFinanceAssignment(employee, employee);
    }

    @Test
    void assignFinanceReviewer_throwsEntityNotFoundWhenEmployeeIsMissing() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        EntityNotFoundException exception = assertThrows(
                EntityNotFoundException.class,
                () -> userService.assignFinanceReviewer(99L, 3L));

        assertEquals("Employee not found with id: 99", exception.getMessage());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void assignFinanceReviewer_throwsEntityNotFoundWhenReviewerIsMissing() {
        User employee = createUser(1L, "Alice Smith", "alice@example.com", UserRole.EMPLOYEE);
        when(userRepository.findById(1L)).thenReturn(Optional.of(employee));
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        EntityNotFoundException exception = assertThrows(
                EntityNotFoundException.class,
                () -> userService.assignFinanceReviewer(1L, 99L));

        assertEquals("Finance reviewer not found with id: 99", exception.getMessage());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void registerUser_succeedsAndReturnsEmployeeResponse() {
        UserRegistrationRequest request = new UserRegistrationRequest(
                "  Alice Smith  ",
                "alice@example.com",
                "StrongPass123"
        );
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User userToSave = invocation.getArgument(0);
            userToSave.setId(10L);
            LocalDateTime now = LocalDateTime.of(2026, 12, 13, 14, 0, 0);
            userToSave.setCreatedAt(now);
            userToSave.setUpdatedAt(now);
            return userToSave;
        });

        UserResponse response = userService.registerUser(request);

        assertNotNull(response);
        assertEquals(10L, response.getId());
        assertEquals("Alice Smith", response.getFullName());
        assertEquals("alice@example.com", response.getEmail());
        assertEquals(UserRole.EMPLOYEE, response.getRole());
        assertTrue(response.getActive());
        assertNotNull(response.getCreatedAt());
        assertNotNull(response.getUpdatedAt());
    }

    @Test
    void registerUser_normalizesEmailAndTrimsFullName() {
        UserRegistrationRequest request = new UserRegistrationRequest(
                "  Alice Smith  ",
                "  Alice.Smith@Example.COM  ",
                "StrongPass123"
        );
        when(userRepository.existsByEmail("alice.smith@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = userService.registerUser(request);

        verify(userRepository).existsByEmail("alice.smith@example.com");
        assertEquals("Alice Smith", response.getFullName());
        assertEquals("alice.smith@example.com", response.getEmail());
    }

    @Test
    void registerUser_hashesPasswordWithBCryptAndAssignsEmployeeRole() {
        String rawPassword = "StrongPass123";
        UserRegistrationRequest request = new UserRegistrationRequest(
                "Alice Smith",
                "alice@example.com",
                rawPassword
        );
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        userService.registerUser(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User savedUser = userCaptor.getValue();

        assertNotEquals(rawPassword, savedUser.getPasswordHash());
        assertTrue(savedUser.getPasswordHash().startsWith("$2"));
        assertTrue(passwordEncoder.matches(rawPassword, savedUser.getPasswordHash()));
        assertEquals(UserRole.EMPLOYEE, savedUser.getRole());
        assertTrue(savedUser.getActive());
    }

    @Test
    void registerUser_throwsDuplicateEmailExceptionWhenEmailAlreadyExists() {
        UserRegistrationRequest request = new UserRegistrationRequest(
                "Alice Smith",
                "  ALICE@example.com ",
                "StrongPass123"
        );
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(true);

        DuplicateEmailException exception = assertThrows(
                DuplicateEmailException.class,
                () -> userService.registerUser(request)
        );

        assertEquals("An account with email 'alice@example.com' already exists.", exception.getMessage());
        verify(userRepository, never()).save(any(User.class));
    }

    private User createUser(Long id, String fullName, String email, UserRole role) {
        User user = new User(fullName, email, "hashed-password", role);
        user.setId(id);
        return user;
    }

    private void assertInvalidAssignment(User employee, User manager) {
        when(userRepository.findById(employee.getId())).thenReturn(Optional.of(employee));
        if (!employee.getId().equals(manager.getId())) {
            when(userRepository.findById(manager.getId())).thenReturn(Optional.of(manager));
        }

        assertThrows(
                InvalidManagerAssignmentException.class,
                () -> userService.assignManager(employee.getId(), manager.getId()));

        verify(userRepository, never()).save(any(User.class));
    }

    private void assertInvalidFinanceAssignment(User employee, User financeReviewer) {
        when(userRepository.findById(employee.getId())).thenReturn(Optional.of(employee));
        if (employee.getRole() == UserRole.EMPLOYEE
                && Boolean.TRUE.equals(employee.getActive())
                && !employee.getId().equals(financeReviewer.getId())) {
            when(userRepository.findById(financeReviewer.getId()))
                    .thenReturn(Optional.of(financeReviewer));
        }

        assertThrows(
                InvalidFinanceAssignmentException.class,
                () -> userService.assignFinanceReviewer(
                        employee.getId(),
                        financeReviewer.getId()));

        verify(userRepository, never()).save(any(User.class));
    }
}
