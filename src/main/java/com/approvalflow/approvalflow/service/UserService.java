package com.approvalflow.approvalflow.service;

import com.approvalflow.approvalflow.dto.UserRegistrationRequest;
import com.approvalflow.approvalflow.dto.UserResponse;
import com.approvalflow.approvalflow.entity.User;
import com.approvalflow.approvalflow.entity.UserRole;
import com.approvalflow.approvalflow.exception.DuplicateEmailException;
import com.approvalflow.approvalflow.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import java.util.Locale;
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

    public User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new EntityNotFoundException("User not found with email: " + email));
    }
}
