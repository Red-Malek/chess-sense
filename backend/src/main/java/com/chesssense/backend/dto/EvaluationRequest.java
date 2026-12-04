package com.chesssense.backend.dto;

import com.chesssense.backend.entity.Verdict;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

@Schema(description = "The player's answer for one session position")
public record EvaluationRequest(
    @NotNull Verdict verdict,
    @Schema(example = "75", description = "Confidence, 50-100") @NotNull @Min(50) @Max(100) Integer confidence,
    @Schema(description = "Optional seconds spent on the position") @Min(0) @Max(86400) Integer secondsSpent,
    @Schema(example = "[\"e2e4\", \"e7e5\"]",
        description = "Optional calculation line as UCI moves from the position's FEN. "
            + "Omitted or empty means no line was submitted. Every move is checked for legality.")
    @Size(max = 60) List<String> line) {
}
