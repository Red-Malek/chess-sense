package com.chesssense.backend.mapper;

import com.chesssense.backend.dto.EvaluationResponse;
import com.chesssense.backend.entity.Evaluation;
import com.chesssense.backend.entity.Position;
import com.chesssense.backend.entity.SessionPosition;

/** Builds the post-submission view. This is the ONLY place a player DTO carries reference data. */
public final class EvaluationMapper {

    private EvaluationMapper() {
    }

    public static EvaluationResponse toResponse(Evaluation e, boolean sessionCompleted) {
        SessionPosition sp = e.getSessionPosition();
        Position p = sp.getPosition();
        return new EvaluationResponse(
            e.getId(), sp.getId(), sp.getOrderIndex(), p.getId(),
            e.getUserVerdict(), e.getConfidence(), e.getSecondsSpent(), e.getSubmittedAt(),
            p.getCorrectVerdict(), e.getUserVerdict() == p.getCorrectVerdict(),
            p.getExplanation(), sessionCompleted);
    }
}
