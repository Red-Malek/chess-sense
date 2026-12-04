package com.chesssense.backend.mapper;

import com.chesssense.backend.dto.EvaluationResponse;
import com.chesssense.backend.entity.Evaluation;
import com.chesssense.backend.entity.LineStatus;
import com.chesssense.backend.entity.Position;
import com.chesssense.backend.entity.SessionPosition;

/** Builds the post-submission view. This is the ONLY place a player DTO carries reference data. */
public final class EvaluationMapper {

    private EvaluationMapper() {
    }

    public static EvaluationResponse toResponse(Evaluation e, boolean sessionCompleted) {
        SessionPosition sp = e.getSessionPosition();
        Position p = sp.getPosition();
        boolean correct = e.getUserVerdict() == p.getCorrectVerdict();
        Integer matchedIndex = e.getMatchedReferenceLine() == null
            ? null : e.getMatchedReferenceLine().getLineIndex();
        return new EvaluationResponse(
            e.getId(), sp.getId(), sp.getOrderIndex(), p.getId(),
            e.getUserVerdict(), e.getConfidence(), e.getSecondsSpent(), e.getSubmittedAt(),
            p.getCorrectVerdict(), correct, p.getExplanation(), sessionCompleted,
            e.getLineStatus(), LineMapper.submittedLine(e), matchedIndex,
            LineMapper.referenceLines(p), isReviewSuggested(correct, e.getLineStatus()));
    }

    /** A wrong verdict backed by an accepted reference line hints at inconsistent reference data. */
    public static boolean isReviewSuggested(boolean verdictCorrect, LineStatus lineStatus) {
        return !verdictCorrect && lineStatus == LineStatus.ACCEPTED;
    }
}
