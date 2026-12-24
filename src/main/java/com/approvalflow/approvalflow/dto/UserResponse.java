package com.approvalflow.approvalflow.dto;

import com.approvalflow.approvalflow.entity.User;
import com.approvalflow.approvalflow.entity.UserRole;
import java.time.LocalDateTime;

/**
 * Response DTO exposing safe user details without sensitive fields such as passwordHash.
 */
public class UserResponse {

    private final Long id;
    private final String fullName;
    private final String email;
    private final UserRole role;
    private final Boolean active;
    private final Long financeReviewerId;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    public UserResponse(
            Long id,
            String fullName,
            String email,
            UserRole role,
            Boolean active,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
        this(id, fullName, email, role, active, null, createdAt, updatedAt);
    }

    public UserResponse(
            Long id,
            String fullName,
            String email,
            UserRole role,
            Boolean active,
            Long financeReviewerId,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.role = role;
        this.active = active;
        this.financeReviewerId = financeReviewerId;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.getActive(),
                user.getFinanceReviewer() == null
                        ? null
                        : user.getFinanceReviewer().getId(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }

    public Long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public UserRole getRole() {
        return role;
    }

    public Boolean getActive() {
        return active;
    }

    public Long getFinanceReviewerId() {
        return financeReviewerId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
