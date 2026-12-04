package com.tribunaltrack.identity.api.dto;

import com.tribunaltrack.identity.domain.model.User;
import java.time.Instant;

/** User projection returned to clients — never exposes the password hash. */
public record UserResponse(
        Long id,
        String username,
        String displayName,
        String email,
        String role,
        boolean enabled,
        boolean locked,
        Instant lastLoginAt) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.id(),
                user.username().value(),
                user.displayName(),
                user.email(),
                user.role().name().value(),
                user.isEnabled(),
                user.isLocked(),
                user.lastLoginAt());
    }
}
