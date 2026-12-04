package com.chesssense.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Credentials")
public record LoginRequest(
    @Schema(example = "player@example.com") @NotBlank @Size(max = 255) String email,
    @NotBlank @Size(max = 72) String password) {
}
