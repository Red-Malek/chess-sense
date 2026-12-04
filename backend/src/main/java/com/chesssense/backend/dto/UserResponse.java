package com.chesssense.backend.dto;

import com.chesssense.backend.entity.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "The signed-in user's profile")
public record UserResponse(Long id, String username, String email, Role role, Instant createdAt) {
}
