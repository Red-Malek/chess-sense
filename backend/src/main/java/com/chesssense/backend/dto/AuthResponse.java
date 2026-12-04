package com.chesssense.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "A signed access token for the Authorization: Bearer header")
public record AuthResponse(
    String accessToken,
    @Schema(example = "Bearer") String tokenType,
    Instant expiresAt,
    UserResponse user) {
}
