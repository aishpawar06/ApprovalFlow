package com.approvalflow.approvalflow.service;

import com.approvalflow.approvalflow.dto.UserRegistrationRequest;
import com.approvalflow.approvalflow.dto.UserResponse;
import com.approvalflow.approvalflow.entity.User;
import com.approvalflow.approvalflow.entity.UserRole;
import com.approvalflow.approvalflow.exception.DuplicateEmailException;
import com.approvalflow.approvalflow.exception.InvalidFinanceAssignmentException;
import com.approvalflow.approvalflow.exception.InvalidManagerAssignmentException;
import com.approvalflow.approvalflow.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import java.util.Locale;
import java.util.Objects;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service layer for user lookup and registration operations in ApprovalFlow.
 */
@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserResponse registerUser(UserRegistrationRequest request) {
        String trimmedFullName = request.getFullName().trim();
        String normalizedEmail = request.getEmail().trim().toLowerCase(Locale.ROOT);

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateEmailException("An account with email '" + normalizedEmail + "' already exists.");
        }

        String passwordHash = passwordEncoder.encode(request.getPassword());

        User user = new User(trimmedFullName, normalizedEmail, passwordHash, UserRole.EMPLOYEE);
        user.setActive(true);

        User savedUser = userRepository.save(user);
        return UserResponse.from(savedUser);
    }

    public User getUserById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("User not found with id: " + id));
    }

    @Transactional
    public User assignManager(Long employeeId, Long managerId) {
        User employee = userRepository.findById(employeeId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Employee not found with id: " + employeeId));
        User manager = userRepository.findById(managerId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Manager not found with id: " + managerId));

        if (Objects.equals(employee.getId(), manager.getId())) {
            throw new InvalidManagerAssignmentException(
                    "A user cannot be assigned as their own manager");
        }
        if (employee.getRole() != UserRole.EMPLOYEE) {
            throw new InvalidManagerAssignmentException(
                    "Employee user must have EMPLOYEE role");
        }
        if (!Boolean.TRUE.equals(employee.getActive())) {
            throw new InvalidManagerAssignmentException(
                    "Employee user must be active");
        }
        if (manager.getRole() != UserRole.MANAGER) {
            throw new InvalidManagerAssignmentException(
                    "Manager user must have MANAGER role");
        }
        if (!Boolean.TRUE.equals(manager.getActive())) {
            throw new InvalidManagerAssignmentException(
                    "Manager user must be active");
        }

        employee.setManager(manager);
        return userRepository.save(employee);
    }

    @Transactional
    public User assignFinanceReviewer(Long employeeId, Long financeReviewerId) {
        User employee = userRepository.findById(employeeId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Employee not found with id: " + employeeId));

        if (!Boolean.TRUE.equals(employee.getActive())) {
            throw new InvalidFinanceAssignmentException(
                    "Employee user must be active");
        }
        if (employee.getRole() != UserRole.EMPLOYEE) {
            throw new InvalidFinanceAssignmentException(
                    "Employee user must have EMPLOYEE role");
        }

        if (Objects.equals(employee.getId(), financeReviewerId)) {
            throw new InvalidFinanceAssignmentException(
                    "A user cannot be assigned as their own Finance reviewer");
        }

        User financeReviewer = userRepository.findById(financeReviewerId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Finance reviewer not found with id: " + financeReviewerId));

        if (!Boolean.TRUE.equals(financeReviewer.getActive())) {
            throw new InvalidFinanceAssignmentException(
                    "Finance reviewer must be active");
        }
        if (financeReviewer.getRole() != UserRole.FINANCE) {
            throw new InvalidFinanceAssignmentException(
                    "Finance reviewer must have FINANCE role");
        }

        employee.setFinanceReviewer(financeReviewer);
        return userRepository.save(employee);
    }

    public User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new EntityNotFoundException("User not found with email: " + email));
    }
}
