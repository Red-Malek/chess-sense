package com.chesssense.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Data to create or replace a category")
public record CategoryRequest(
    @Schema(example = "Tactical") @NotBlank @Size(max = 50) String name,
    @Size(max = 500) String description) {
}
