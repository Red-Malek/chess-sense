package com.chesssense.backend.dto;

import com.chesssense.backend.entity.Difficulty;
import com.chesssense.backend.entity.GamePhase;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Filters the session was created with; empty list / null = unrestricted")
public record SessionConfiguration(List<CategoryResponse> categories, Difficulty difficulty, GamePhase gamePhase) {
}
