package com.chesssense.backend.mapper;

import com.chesssense.backend.dto.UserResponse;
import com.chesssense.backend.entity.User;

public final class UserMapper {

    private UserMapper() {
    }

    /** Never exposes the password hash. */
    public static UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getEmail(), user.getRole(), user.getCreatedAt());
    }
}
