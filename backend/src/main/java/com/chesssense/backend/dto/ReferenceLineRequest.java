package com.chesssense.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

@Schema(description = "An accepted reference line, as UCI moves played from the position's FEN")
public record ReferenceLineRequest(
    @Schema(example = "[\"e2e4\", \"e7e5\", \"g1f3\"]") @NotEmpty @Size(max = 40) List<@NotBlank String> moves,
    @Size(max = 500) String comment) {
}
