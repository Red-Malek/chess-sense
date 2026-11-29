package com.chesssense.backend.dto;

import com.chesssense.backend.entity.Difficulty;
import com.chesssense.backend.entity.GamePhase;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * What a player may see. It deliberately has NO verdict and NO explanation: reference answers
 * are only revealed after a submission is accepted.
 */
@Schema(description = "A position as shown to players, without any reference answer")
public record PositionPlayResponse(
    Long id,
    String fen,
    Difficulty difficulty,
    GamePhase gamePhase,
    List<CategoryResponse> categories) {
}
