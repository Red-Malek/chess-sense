package com.chesssense.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.chesssense.backend.dto.EvaluationRequest;
import com.chesssense.backend.dto.EvaluationResponse;
import com.chesssense.backend.entity.Position;
import com.chesssense.backend.entity.SessionPosition;
import com.chesssense.backend.entity.SessionStatus;
import com.chesssense.backend.entity.TrainingSession;
import com.chesssense.backend.entity.User;
import com.chesssense.backend.entity.Verdict;
import com.chesssense.backend.exception.BadRequestException;
import com.chesssense.backend.exception.ConflictException;
import com.chesssense.backend.exception.ResourceNotFoundException;
import com.chesssense.backend.repository.EvaluationRepository;
import com.chesssense.backend.repository.SessionPositionRepository;
import com.chesssense.backend.repository.TrainingSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class EvaluationServiceTest {

    private static final long ME = 1L;

    private EvaluationRepository evaluations;
    private SessionPositionRepository sessionPositions;
    private TrainingSessionRepository sessions;
    private EvaluationService service;
    private TrainingSession session;
    private SessionPosition sp;

    @BeforeEach
    void setUp() {
        evaluations = mock(EvaluationRepository.class);
        sessionPositions = mock(SessionPositionRepository.class);
        sessions = mock(TrainingSessionRepository.class);
        CurrentUserProvider currentUser = mock(CurrentUserProvider.class);

        User me = new User();
        ReflectionTestUtils.setField(me, "id", ME);
        when(currentUser.current()).thenReturn(me);

        sp = sessionPositionOwnedBy(ME, Verdict.WHITE_BETTER);
        session = sp.getTrainingSession();
        when(sessionPositions.findById(100L)).thenReturn(java.util.Optional.of(sp));
        when(evaluations.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(sessionPositions.countByTrainingSessionId(10L)).thenReturn(3L);
        when(evaluations.countBySessionPositionTrainingSessionId(10L)).thenReturn(1L);

        service = new EvaluationService(evaluations, sessionPositions, sessions, currentUser);
    }

    private static SessionPosition sessionPositionOwnedBy(long ownerId, Verdict correct) {
        User owner = new User();
        ReflectionTestUtils.setField(owner, "id", ownerId);
        TrainingSession s = new TrainingSession();
        s.setUser(owner);
        ReflectionTestUtils.setField(s, "id", 10L);
        Position p = new Position();
        ReflectionTestUtils.setField(p, "id", 5L);
        p.setCorrectVerdict(correct);
        p.setExplanation("Because of the bishop pair.");
        SessionPosition result = new SessionPosition();
        result.setTrainingSession(s);
        result.setPosition(p);
        result.setOrderIndex(0);
        ReflectionTestUtils.setField(result, "id", 100L);
        return result;
    }

    private static EvaluationRequest answer(Verdict v, int confidence) {
        return new EvaluationRequest(v, confidence, 30);
    }

    @Test
    void acceptedAnswerRevealsReferenceVerdictAndExplanation() {
        EvaluationResponse response = service.submit(100L, answer(Verdict.WHITE_BETTER, 80));

        assertThat(response.correct()).isTrue();
        assertThat(response.correctVerdict()).isEqualTo(Verdict.WHITE_BETTER);
        assertThat(response.explanation()).isEqualTo("Because of the bishop pair.");
        assertThat(response.confidence()).isEqualTo(80);
        assertThat(response.secondsSpent()).isEqualTo(30);
        assertThat(response.sessionCompleted()).isFalse();
        assertThat(session.getStatus()).isEqualTo(SessionStatus.IN_PROGRESS);
    }

    @Test
    void wrongVerdictIsMarkedIncorrect() {
        EvaluationResponse response = service.submit(100L, answer(Verdict.BLACK_BETTER, 60));
        assertThat(response.correct()).isFalse();
        assertThat(response.correctVerdict()).isEqualTo(Verdict.WHITE_BETTER);
    }

    @Test
    void lastAnswerCompletesTheSession() {
        when(evaluations.countBySessionPositionTrainingSessionId(10L)).thenReturn(3L);

        EvaluationResponse response = service.submit(100L, answer(Verdict.EQUAL, 50));

        assertThat(response.sessionCompleted()).isTrue();
        assertThat(session.getStatus()).isEqualTo(SessionStatus.COMPLETED);
        assertThat(session.getCompletedAt()).isNotNull();
        verify(sessions).save(session);
    }

    @Test
    void rejectsConfidenceOutsideRange() {
        assertThatThrownBy(() -> service.submit(100L, answer(Verdict.EQUAL, 49)))
            .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.submit(100L, answer(Verdict.EQUAL, 101)))
            .isInstanceOf(BadRequestException.class);
        verify(evaluations, never()).saveAndFlush(any());
    }

    @Test
    void acceptsBoundaryConfidences() {
        service.submit(100L, answer(Verdict.EQUAL, 50));
        // second call on the same mock position is fine here: existsBy... defaults to false
        service.submit(100L, answer(Verdict.EQUAL, 100));
    }

    @Test
    void rejectsSecondAnswerForSamePosition() {
        when(evaluations.existsBySessionPositionId(100L)).thenReturn(true);

        assertThatThrownBy(() -> service.submit(100L, answer(Verdict.EQUAL, 70)))
            .isInstanceOf(ConflictException.class);
        verify(evaluations, never()).saveAndFlush(any());
    }

    @Test
    void otherPlayersSessionPositionLooksLikeNotFound() {
        SessionPosition foreign = sessionPositionOwnedBy(999L, Verdict.EQUAL);
        when(sessionPositions.findById(200L)).thenReturn(java.util.Optional.of(foreign));

        assertThatThrownBy(() -> service.submit(200L, answer(Verdict.EQUAL, 70)))
            .isInstanceOf(ResourceNotFoundException.class);
        verify(evaluations, never()).saveAndFlush(any());
    }

    @Test
    void unknownSessionPositionIsNotFound() {
        assertThatThrownBy(() -> service.submit(12345L, answer(Verdict.EQUAL, 70)))
            .isInstanceOf(ResourceNotFoundException.class);
    }
}
