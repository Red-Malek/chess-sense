package com.chesssense.backend.dto;

import com.chesssense.backend.entity.LineStatus;
import com.chesssense.backend.entity.Verdict;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/**
 * An accepted answer together with the revealed reference data. Verdict correctness
 * ({@code correct}) and line acceptance ({@code lineStatus}) are separate on purpose.
 */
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
    @Schema(description = "True when the verdict equals the reference verdict") boolean correct,
    String explanation,
    @Schema(description = "True when this answer completed the session") boolean sessionCompleted,
    @Schema(description = "Whether the submitted line matched an accepted reference line") LineStatus lineStatus,
    @Schema(description = "The player's submitted line; empty when none was submitted") List<LineMoveResponse> submittedLine,
    @Schema(description = "Index of the matched reference line when lineStatus is ACCEPTED") Integer matchedReferenceLineIndex,
    @Schema(description = "Accepted reference lines, revealed only after submission") List<ReferenceLineResponse> referenceLines,
    @Schema(description = "Wrong verdict but accepted line: the reference data may need review")
    boolean referenceReviewSuggested) {
}
