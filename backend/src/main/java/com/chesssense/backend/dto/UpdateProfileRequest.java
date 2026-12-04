package com.chesssense.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Profile fields the player may change")
public record UpdateProfileRequest(
    @NotBlank @Size(min = 3, max = 30)
    @Pattern(regexp = "[A-Za-z0-9_.-]+", message = "may contain letters, digits, '_', '.' and '-' only")
    String username) {
}
