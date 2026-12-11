package com.chesssense.backend.service;

import com.chesssense.backend.dto.PositionPlayResponse;
import com.chesssense.backend.dto.SessionCreateRequest;
import com.chesssense.backend.dto.SessionPositionResponse;
import com.chesssense.backend.dto.SessionResponse;
import com.chesssense.backend.entity.Position;
import com.chesssense.backend.entity.SessionPosition;
import com.chesssense.backend.entity.SessionStatus;
import com.chesssense.backend.entity.TrainingSession;
import com.chesssense.backend.exception.BadRequestException;
import com.chesssense.backend.exception.ConflictException;
import com.chesssense.backend.exception.ResourceNotFoundException;
import com.chesssense.backend.mapper.PositionMapper;
import com.chesssense.backend.mapper.SessionMapper;
import com.chesssense.backend.repository.CategoryRepository;
import com.chesssense.backend.repository.EvaluationRepository;
import com.chesssense.backend.repository.SessionPositionRepository;
import com.chesssense.backend.repository.TrainingSessionRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SessionService {

    private final TrainingSessionRepository sessions;
    private final SessionPositionRepository sessionPositions;
    private final EvaluationRepository evaluations;
    private final EligiblePositions eligiblePositions;
    private final CurrentUserProvider currentUser;
    private final CategoryRepository categories;
    private final Random random;

    @Autowired
    public SessionService(TrainingSessionRepository sessions, SessionPositionRepository sessionPositions,
                          EvaluationRepository evaluations, EligiblePositions eligiblePositions,
                          CurrentUserProvider currentUser, CategoryRepository categories) {
        this(sessions, sessionPositions, evaluations, eligiblePositions, currentUser, categories, new Random());
    }

    /** Visible for tests: a seeded Random makes the selection reproducible. */
    SessionService(TrainingSessionRepository sessions, SessionPositionRepository sessionPositions,
                   EvaluationRepository evaluations, EligiblePositions eligiblePositions,
                   CurrentUserProvider currentUser, CategoryRepository categories, Random random) {
        this.sessions = sessions;
        this.sessionPositions = sessionPositions;
        this.evaluations = evaluations;
        this.eligiblePositions = eligiblePositions;
        this.currentUser = currentUser;
        this.categories = categories;
        this.random = random;
    }

    /** Never silently shortens: a request larger than the eligible pool is rejected. */
    @Transactional
    public SessionResponse create(SessionCreateRequest request) {
        List<Position> pool = new ArrayList<>(
            eligiblePositions.find(request.categoryIds(), request.difficulty(), request.gamePhase()));
        int wanted = request.count();
        if (pool.isEmpty()) {
            throw new BadRequestException("No positions match the selected filters");
        }
        if (wanted > pool.size()) {
            throw new BadRequestException("Requested " + wanted + " positions but only "
                + pool.size() + " match the selected filters");
        }

        Collections.shuffle(pool, random); // pool is distinct, so the first N never repeat

        TrainingSession session = new TrainingSession();
        session.setUser(currentUser.current());
        session.setRequestedPositionCount(wanted);
        // remember the configuration the session was created with
        session.setDifficultyFilter(request.difficulty());
        session.setGamePhaseFilter(request.gamePhase());
        if (request.categoryIds() != null && !request.categoryIds().isEmpty()) {
            session.setCategoryFilter(new HashSet<>(categories.findAllById(request.categoryIds())));
        }
        TrainingSession saved = sessions.save(session);

        List<SessionPosition> chosen = new ArrayList<>(wanted);
        for (int i = 0; i < wanted; i++) {
            SessionPosition sp = new SessionPosition();
            sp.setTrainingSession(saved);
            sp.setPosition(pool.get(i));
            sp.setOrderIndex(i);
            chosen.add(sp);
        }
        sessionPositions.saveAll(chosen);
        return SessionMapper.toResponse(saved, wanted, 0);
    }

    public List<SessionResponse> list() {
        Long userId = currentUser.current().getId();
        return sessions.findByUserIdOrderByCreatedAtDesc(userId).stream().map(this::summarize).toList();
    }

    public SessionResponse get(Long id) {
        return summarize(owned(id));
    }

    public SessionPositionResponse getPosition(Long sessionId, int orderIndex) {
        TrainingSession session = owned(sessionId);
        SessionPosition sp = sessionPositions.findByTrainingSessionIdAndOrderIndex(session.getId(), orderIndex)
            .orElseThrow(() -> new ResourceNotFoundException(
                "Session " + sessionId + " has no position at index " + orderIndex));
        PositionPlayResponse position = PositionMapper.toPlay(sp.getPosition());
        int total = (int) sessionPositions.countByTrainingSessionId(session.getId());
        boolean answered = evaluations.existsBySessionPositionId(sp.getId());
        return new SessionPositionResponse(sp.getId(), sp.getOrderIndex(), total, answered, position);
    }

    /** Completes a session once every position is answered. Idempotent. */
    @Transactional
    public SessionResponse complete(Long id) {
        TrainingSession session = owned(id);
        if (session.getStatus() == SessionStatus.COMPLETED) {
            return summarize(session);
        }
        int total = (int) sessionPositions.countByTrainingSessionId(id);
        int answered = (int) evaluations.countBySessionPositionTrainingSessionId(id);
        if (answered < total) {
            throw new ConflictException("Answer all positions before completing the session ("
                + answered + " of " + total + " answered)");
        }
        session.setStatus(SessionStatus.COMPLETED);
        session.setCompletedAt(Instant.now());
        return SessionMapper.toResponse(sessions.save(session), total, answered);
    }

    /**
     * Ends a session early so the player can start over with other filters. Answers already
     * given are kept. Idempotent; a completed session cannot be ended.
     */
    @Transactional
    public SessionResponse abandon(Long id) {
        TrainingSession session = owned(id);
        if (session.getStatus() == SessionStatus.COMPLETED) {
            throw new ConflictException("A completed session cannot be ended");
        }
        if (session.getStatus() == SessionStatus.IN_PROGRESS) {
            session.setStatus(SessionStatus.ABANDONED);
            sessions.save(session);
        }
        return summarize(session);
    }

    /** Someone else's session looks exactly like a missing one: no information leak. */
    private TrainingSession owned(Long id) {
        return sessions.findByIdAndUserId(id, currentUser.current().getId())
            .orElseThrow(() -> new ResourceNotFoundException("Session " + id + " not found"));
    }

    private SessionResponse summarize(TrainingSession s) {
        int total = (int) sessionPositions.countByTrainingSessionId(s.getId());
        int answered = (int) evaluations.countBySessionPositionTrainingSessionId(s.getId());
        return SessionMapper.toResponse(s, total, answered);
    }
}
