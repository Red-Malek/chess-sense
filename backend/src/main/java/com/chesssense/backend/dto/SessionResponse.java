package com.chesssense.backend.dto;

import com.chesssense.backend.entity.SessionStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "A training session of the current player")
public record SessionResponse(
    Long id,
    SessionStatus status,
    int requestedPositionCount,
    int positionCount,
    int answeredCount,
    Instant createdAt,
    Instant completedAt,
    SessionConfiguration configuration) {
}
