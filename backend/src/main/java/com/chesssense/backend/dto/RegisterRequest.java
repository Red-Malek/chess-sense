package com.chesssense.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "New player account")
public record RegisterRequest(
    @Schema(example = "magnus_fan") @NotBlank @Size(min = 3, max = 30)
    @Pattern(regexp = "[A-Za-z0-9_.-]+", message = "may contain letters, digits, '_', '.' and '-' only")
    String username,
    @Schema(example = "player@example.com") @NotBlank @Email @Size(max = 255) String email,
    @Schema(example = "correct-horse-battery") @NotBlank @Size(min = 8, max = 72,
        message = "must be between 8 and 72 characters") String password) {
}
