package com.chesssense.backend.dto;

import com.chesssense.backend.entity.Difficulty;
import com.chesssense.backend.entity.GamePhase;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.Set;

@Schema(description = "Filters and length for a new training session. Omitted filters mean unrestricted.")
public record SessionCreateRequest(
    @Schema(description = "Match positions in ANY of these categories (OR). Omit or empty = all.")
    Set<Long> categoryIds,
    Difficulty difficulty,
    GamePhase gamePhase,
    @Schema(example = "10", description = "Number of positions; rejected if more than the eligible pool")
    @NotNull @Min(1) @Max(100) Integer count) {
}
