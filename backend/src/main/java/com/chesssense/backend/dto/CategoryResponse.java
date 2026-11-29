package com.chesssense.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "A position category")
public record CategoryResponse(Long id, String name, String description) {
}
