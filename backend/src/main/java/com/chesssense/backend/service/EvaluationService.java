package com.chesssense.backend.service;

import com.chesssense.backend.chess.LineValidator.ValidatedMove;
import com.chesssense.backend.dto.EvaluationRequest;
import com.chesssense.backend.dto.EvaluationResponse;
import com.chesssense.backend.dto.ReferenceReviewItem;
import com.chesssense.backend.entity.Evaluation;
import com.chesssense.backend.entity.LineStatus;
import com.chesssense.backend.entity.Position;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class EvaluationService {

    private static final Logger log = LoggerFactory.getLogger(EvaluationService.class);

    static final int MIN_CONFIDENCE = 50;
    static final int MAX_CONFIDENCE = 100;

    private final EvaluationRepository evaluations;
    private final SessionPositionRepository sessionPositions;
    private final TrainingSessionRepository sessions;
    private final CurrentUserProvider currentUser;
    private final CalculationLineService lines;

    public EvaluationService(EvaluationRepository evaluations, SessionPositionRepository sessionPositions,
                             TrainingSessionRepository sessions, CurrentUserProvider currentUser,
                             CalculationLineService lines) {
        this.evaluations = evaluations;
        this.sessionPositions = sessionPositions;
        this.sessions = sessions;
        this.currentUser = currentUser;
        this.lines = lines;
    }

    /**
     * Accepts one answer per session position and reveals the reference answer in the result.
     * The optional calculation line is validated move by move from the position FEN, normalized
     * to UCI, compared with the position's accepted reference lines and stored with the
     * evaluation. Verdict correctness and line acceptance are recorded independently.
     */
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
        if (session.getStatus() == SessionStatus.ABANDONED) {
            throw new ConflictException("This session was ended; start a new one to keep training");
        }
        if (evaluations.existsBySessionPositionId(sessionPositionId)) {
            throw new ConflictException("This position has already been answered");
        }

        Position position = sp.getPosition();
        List<ValidatedMove> submittedLine = lines.validateSubmittedLine(position.getFen(), request.line());
        CalculationLineService.LineMatch match = lines.match(submittedLine, position.getReferenceLines());

        Evaluation evaluation = new Evaluation();
        evaluation.setSessionPosition(sp);
        evaluation.setUserVerdict(request.verdict());
        evaluation.setConfidence((short) confidence);
        evaluation.setSecondsSpent(request.secondsSpent());
        evaluation.setLineStatus(match.status());
        evaluation.setMatchedReferenceLine(match.matchedLine());
        if (!submittedLine.isEmpty()) {
            evaluation.addLine(lines.toSubmittedLine(submittedLine));
        }
        Evaluation saved = evaluations.saveAndFlush(evaluation);

        if (request.verdict() != position.getCorrectVerdict() && match.status() == LineStatus.ACCEPTED) {
            log.warn("Reference data review suggested: position {} has reference verdict {} but evaluation {} "
                    + "matched reference line {} with verdict {}", position.getId(),
                position.getCorrectVerdict(), saved.getId(), match.matchedLine().getLineIndex(),
                request.verdict());
        }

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

    /** Administrators: wrong verdicts whose line matched a reference line, newest first. */
    public List<ReferenceReviewItem> referenceReviewQueue() {
        return evaluations.findAcceptedLinesWithWrongVerdict().stream()
            .map(e -> {
                Position p = e.getSessionPosition().getPosition();
                Integer lineIndex = e.getMatchedReferenceLine() == null
                    ? null : e.getMatchedReferenceLine().getLineIndex();
                return new ReferenceReviewItem(e.getId(), p.getId(), p.getFen(), e.getUserVerdict(),
                    p.getCorrectVerdict(), lineIndex, e.getSubmittedAt());
            })
            .toList();
    }

    private static ResourceNotFoundException notFound(Long id) {
        return new ResourceNotFoundException("Session position " + id + " not found");
    }
}
