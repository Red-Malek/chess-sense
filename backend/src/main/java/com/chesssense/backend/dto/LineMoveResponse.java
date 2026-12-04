package com.chesssense.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "One ply of a calculation line")
public record LineMoveResponse(
    @Schema(example = "g1f3", description = "Normalized UCI move") String uci,
    @Schema(example = "Nf3", description = "Standard algebraic notation") String san,
    @Schema(description = "FEN after the move, when stored") String fenAfter) {
}
