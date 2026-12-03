package com.chesssense.backend.dto;

import com.chesssense.backend.entity.Verdict;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "The player's answer for one session position")
public record EvaluationRequest(
    @NotNull Verdict verdict,
    @Schema(example = "75", description = "Confidence, 50-100") @NotNull @Min(50) @Max(100) Integer confidence,
    @Schema(description = "Optional seconds spent on the position") @Min(0) @Max(86400) Integer secondsSpent) {
}
