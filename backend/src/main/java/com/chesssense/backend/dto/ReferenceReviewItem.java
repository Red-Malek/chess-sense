package com.chesssense.backend.dto;

import com.chesssense.backend.entity.Verdict;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "An evaluation whose line matched a reference line although its verdict was wrong. "
    + "This can point at inconsistent reference data and should be reviewed.")
public record ReferenceReviewItem(
    Long evaluationId,
    Long positionId,
    String fen,
    Verdict userVerdict,
    Verdict referenceVerdict,
    Integer matchedReferenceLineIndex,
    Instant submittedAt) {
}
