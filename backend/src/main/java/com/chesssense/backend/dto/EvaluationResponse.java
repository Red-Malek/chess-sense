package com.chesssense.backend.dto;

import com.chesssense.backend.entity.Verdict;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "An accepted answer together with the revealed reference answer")
public record EvaluationResponse(
    Long id,
    Long sessionPositionId,
    int orderIndex,
    Long positionId,
    Verdict userVerdict,
    int confidence,
    Integer secondsSpent,
    Instant submittedAt,
    @Schema(description = "Reference verdict, revealed only after submission") Verdict correctVerdict,
    boolean correct,
    String explanation,
    @Schema(description = "True when this answer completed the session") boolean sessionCompleted) {
}
