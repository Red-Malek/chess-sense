package com.chesssense.backend.dto;

import com.chesssense.backend.entity.Difficulty;
import com.chesssense.backend.entity.GamePhase;
import com.chesssense.backend.entity.Verdict;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "A position including its reference answer (administrators only)")
public record PositionAdminResponse(
    Long id,
    String fen,
    Difficulty difficulty,
    GamePhase gamePhase,
    Verdict correctVerdict,
    String explanation,
    List<CategoryResponse> categories) {
}
