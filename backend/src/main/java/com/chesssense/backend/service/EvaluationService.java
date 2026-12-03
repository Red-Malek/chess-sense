package com.chesssense.backend.service;

import com.chesssense.backend.dto.EvaluationRequest;
import com.chesssense.backend.dto.EvaluationResponse;
import com.chesssense.backend.entity.Evaluation;
import com.chesssense.backend.entity.SessionPosition;
import com.chesssense.backend.entity.SessionStatus;
import com.chesssense.backend.entity.TrainingSession;
import com.chesssense.backend.exception.BadRequestException;
import com.chesssense.backend.exception.ConflictException;
import com.chesssense.backend.exception.ResourceNotFoundException;
import com.chesssense.backend.mapper.EvaluationMapper;
import com.chesssense.backend.repository.EvaluationRepository;
import com.chesssense.backend.repository.SessionPositionRepository;
import com.chesssense.backend.repository.TrainingSessionRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class EvaluationService {

    static final int MIN_CONFIDENCE = 50;
    static final int MAX_CONFIDENCE = 100;

    private final EvaluationRepository evaluations;
    private final SessionPositionRepository sessionPositions;
    private final TrainingSessionRepository sessions;
    private final CurrentUserProvider currentUser;

    public EvaluationService(EvaluationRepository evaluations, SessionPositionRepository sessionPositions,
                             TrainingSessionRepository sessions, CurrentUserProvider currentUser) {
        this.evaluations = evaluations;
        this.sessionPositions = sessionPositions;
        this.sessions = sessions;
        this.currentUser = currentUser;
    }

    /** Accepts one answer per session position and reveals the reference answer in the result. */
    @Transactional
    public EvaluationResponse submit(Long sessionPositionId, EvaluationRequest request) {
        int confidence = request.confidence();
        if (confidence < MIN_CONFIDENCE || confidence > MAX_CONFIDENCE) {
            throw new BadRequestException(
                "Confidence must be between " + MIN_CONFIDENCE + " and " + MAX_CONFIDENCE);
        }

        SessionPosition sp = sessionPositions.findById(sessionPositionId)
            .orElseThrow(() -> notFound(sessionPositionId));
        TrainingSession session = sp.getTrainingSession();
        if (!session.getUser().getId().equals(currentUser.current().getId())) {
            throw notFound(sessionPositionId); // same response as a missing id
        }
        if (evaluations.existsBySessionPositionId(sessionPositionId)) {
            throw new ConflictException("This position has already been answered");
        }

        Evaluation evaluation = new Evaluation();
        evaluation.setSessionPosition(sp);
        evaluation.setUserVerdict(request.verdict());
        evaluation.setConfidence((short) confidence);
        evaluation.setSecondsSpent(request.secondsSpent());
        Evaluation saved = evaluations.saveAndFlush(evaluation);

        long total = sessionPositions.countByTrainingSessionId(session.getId());
        long answered = evaluations.countBySessionPositionTrainingSessionId(session.getId());
        if (answered >= total && session.getStatus() != SessionStatus.COMPLETED) {
            session.setStatus(SessionStatus.COMPLETED);
            session.setCompletedAt(Instant.now());
            sessions.save(session);
        }
        return EvaluationMapper.toResponse(saved, session.getStatus() == SessionStatus.COMPLETED);
    }

    /** Submitted answers of one session, in session order. Reference data only for answered positions. */
    public List<EvaluationResponse> listForSession(Long sessionId) {
        TrainingSession session = sessions.findByIdAndUserId(sessionId, currentUser.current().getId())
            .orElseThrow(() -> new ResourceNotFoundException("Session " + sessionId + " not found"));
        boolean completed = session.getStatus() == SessionStatus.COMPLETED;
        return evaluations
            .findBySessionPositionTrainingSessionIdOrderBySessionPositionOrderIndexAsc(sessionId)
            .stream().map(e -> EvaluationMapper.toResponse(e, completed)).toList();
    }

    private static ResourceNotFoundException notFound(Long id) {
        return new ResourceNotFoundException("Session position " + id + " not found");
    }
}
