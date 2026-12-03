package com.chesssense.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "One position of a session, in session order. Never contains reference answers.")
public record SessionPositionResponse(
    @Schema(description = "Id to use when submitting the evaluation") Long sessionPositionId,
    @Schema(description = "0-based position in the session") int orderIndex,
    int total,
    boolean answered,
    PositionPlayResponse position) {
}
