package com.chesssense.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "An accepted reference line of a position")
public record ReferenceLineResponse(
    @Schema(description = "0-based index of the line within its position") int index,
    List<LineMoveResponse> moves,
    String comment) {
}
