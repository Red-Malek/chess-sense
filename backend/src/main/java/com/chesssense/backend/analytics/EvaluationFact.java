package com.chesssense.backend.analytics;

import com.chesssense.backend.entity.Difficulty;
import com.chesssense.backend.entity.GamePhase;
import com.chesssense.backend.entity.LineStatus;
import com.chesssense.backend.entity.Verdict;
import java.time.Instant;
import java.util.List;

/** One submitted evaluation, flattened for analytics. */
public record EvaluationFact(
    long sessionId,
    Instant submittedAt,
    int confidence,
    Verdict userVerdict,
    Verdict referenceVerdict,
    Difficulty difficulty,
    GamePhase gamePhase,
    List<String> categories,
    LineStatus lineStatus,
    Integer secondsSpent) {

    public boolean correct() {
        return userVerdict == referenceVerdict;
    }
}
