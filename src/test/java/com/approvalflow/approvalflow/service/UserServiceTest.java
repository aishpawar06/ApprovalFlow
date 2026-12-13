package com.approvalflow.approvalflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.approvalflow.approvalflow.entity.User;
import com.approvalflow.approvalflow.entity.UserRole;
import com.approvalflow.approvalflow.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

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

    private User createUser(Long id, String fullName, String email, UserRole role) {
        User user = new User(fullName, email, "hashed-password", role);
        user.setId(id);
        return user;
    }
}
