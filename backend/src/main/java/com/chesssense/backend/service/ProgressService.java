package com.chesssense.backend.service;

import com.chesssense.backend.analytics.CalibrationCalculator;
import com.chesssense.backend.analytics.EvaluationFact;
import com.chesssense.backend.dto.ProgressResponse;
import com.chesssense.backend.entity.Category;
import com.chesssense.backend.entity.Evaluation;
import com.chesssense.backend.entity.Position;
import com.chesssense.backend.entity.SessionStatus;
import com.chesssense.backend.repository.EvaluationRepository;
import com.chesssense.backend.repository.TrainingSessionRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Progress of the signed-in player. The backend is the source of truth for every statistic. */
@Service
@Transactional(readOnly = true)
public class ProgressService {

    private final EvaluationRepository evaluations;
    private final TrainingSessionRepository sessions;
    private final CurrentUserProvider currentUser;

    public ProgressService(EvaluationRepository evaluations, TrainingSessionRepository sessions,
                           CurrentUserProvider currentUser) {
        this.evaluations = evaluations;
        this.sessions = sessions;
        this.currentUser = currentUser;
    }

    public ProgressResponse progress() {
        Long userId = currentUser.current().getId();
        // one query for evaluations + positions + sessions; categories are batch-fetched
        List<EvaluationFact> facts = evaluations.findAllForUser(userId).stream().map(ProgressService::fact).toList();
        int completed = (int) sessions.countByUserIdAndStatus(userId, SessionStatus.COMPLETED);
        int inProgress = (int) sessions.countByUserIdAndStatus(userId, SessionStatus.IN_PROGRESS);
        return CalibrationCalculator.calculate(facts, completed, inProgress);
    }

    private static EvaluationFact fact(Evaluation e) {
        Position p = e.getSessionPosition().getPosition();
        List<String> categories = p.getCategories().stream().map(Category::getName).sorted().toList();
        return new EvaluationFact(e.getSessionPosition().getTrainingSession().getId(), e.getSubmittedAt(),
            e.getConfidence(), e.getUserVerdict(), p.getCorrectVerdict(), p.getDifficulty(), p.getGamePhase(),
            categories, e.getLineStatus(), e.getSecondsSpent());
    }
}
