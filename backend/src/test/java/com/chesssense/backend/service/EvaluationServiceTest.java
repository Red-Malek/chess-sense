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
import com.chesssense.backend.dto.ReferenceLineRequest;
import com.chesssense.backend.entity.Evaluation;
import com.chesssense.backend.entity.LineStatus;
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
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class EvaluationServiceTest {

    private static final long ME = 1L;
    private static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
    private static final CalculationLineService LINES = new CalculationLineService();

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

        service = new EvaluationService(evaluations, sessionPositions, sessions, currentUser, LINES);
    }

    private static SessionPosition sessionPositionOwnedBy(long ownerId, Verdict correct) {
        User owner = new User();
        ReflectionTestUtils.setField(owner, "id", ownerId);
        TrainingSession s = new TrainingSession();
        s.setUser(owner);
        ReflectionTestUtils.setField(s, "id", 10L);
        Position p = new Position();
        ReflectionTestUtils.setField(p, "id", 5L);
        p.setFen(START);
        p.setCorrectVerdict(correct);
        p.setExplanation("Because of the bishop pair.");
        // two accepted reference lines belonging to the POSITION
        LINES.buildReferenceLines(START, List.of(
                new ReferenceLineRequest(List.of("e2e4", "e7e5", "g1f3"), "main line"),
                new ReferenceLineRequest(List.of("d2d4", "d7d5"), null)))
            .forEach(p::addReferenceLine);
        SessionPosition result = new SessionPosition();
        result.setTrainingSession(s);
        result.setPosition(p);
        result.setOrderIndex(0);
        ReflectionTestUtils.setField(result, "id", 100L);
        return result;
    }

    private static EvaluationRequest answer(Verdict v, int confidence) {
        return new EvaluationRequest(v, confidence, 30, null);
    }

    private static EvaluationRequest answerWithLine(Verdict v, String... uci) {
        return new EvaluationRequest(v, 70, 30, List.of(uci));
    }

    private Evaluation savedEvaluation() {
        ArgumentCaptor<Evaluation> captor = ArgumentCaptor.forClass(Evaluation.class);
        verify(evaluations).saveAndFlush(captor.capture());
        return captor.getValue();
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
    void rejectsAnswersForAnEndedSession() {
        session.setStatus(SessionStatus.ABANDONED);

        assertThatThrownBy(() -> service.submit(100L, answer(Verdict.EQUAL, 70)))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("ended");
        verify(evaluations, never()).saveAndFlush(any());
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

    // ------------------------------------------------------------ calculation lines

    @Test
    void lineMatchingTheFirstReferenceLineIsAccepted() {
        EvaluationResponse response = service.submit(100L, answerWithLine(Verdict.WHITE_BETTER, "e2e4", "e7e5", "g1f3"));

        assertThat(response.correct()).isTrue();
        assertThat(response.lineStatus()).isEqualTo(LineStatus.ACCEPTED);
        assertThat(response.matchedReferenceLineIndex()).isZero();
        assertThat(response.submittedLine()).extracting("san").containsExactly("e4", "e5", "Nf3");
        assertThat(response.referenceLines()).hasSize(2);
        assertThat(response.referenceReviewSuggested()).isFalse();

        Evaluation saved = savedEvaluation();
        assertThat(saved.getLineStatus()).isEqualTo(LineStatus.ACCEPTED);
        assertThat(saved.getLines()).hasSize(1);
        assertThat(saved.getLines().get(0).getMoves()).extracting("uciMove").containsExactly("e2e4", "e7e5", "g1f3");
    }

    @Test
    void lineMatchingAnotherReferenceLineIsAccepted() {
        EvaluationResponse response = service.submit(100L, answerWithLine(Verdict.WHITE_BETTER, "D2D4", "d7d5"));

        assertThat(response.lineStatus()).isEqualTo(LineStatus.ACCEPTED);
        assertThat(response.matchedReferenceLineIndex()).isEqualTo(1);
    }

    @Test
    void legalLineMatchingNoReferenceLineIsNotAcceptedButVerdictStaysCorrect() {
        EvaluationResponse response = service.submit(100L, answerWithLine(Verdict.WHITE_BETTER, "e2e4", "e7e5"));

        assertThat(response.correct()).isTrue();
        assertThat(response.lineStatus()).isEqualTo(LineStatus.NOT_ACCEPTED);
        assertThat(response.matchedReferenceLineIndex()).isNull();
        assertThat(savedEvaluation().getLines()).hasSize(1);
    }

    @Test
    void illegalLineIsRejectedAndNothingIsStored() {
        assertThatThrownBy(() -> service.submit(100L, answerWithLine(Verdict.WHITE_BETTER, "e2e4", "e2e4")))
            .isInstanceOf(BadRequestException.class)
            .hasMessageContaining("Move 2");
        verify(evaluations, never()).saveAndFlush(any());
    }

    @Test
    void missingLineIsRecordedAsNotSubmitted() {
        EvaluationResponse response = service.submit(100L, answer(Verdict.WHITE_BETTER, 80));

        assertThat(response.lineStatus()).isEqualTo(LineStatus.NOT_SUBMITTED);
        assertThat(response.submittedLine()).isEmpty();
        Evaluation saved = savedEvaluation();
        assertThat(saved.getLineStatus()).isEqualTo(LineStatus.NOT_SUBMITTED);
        assertThat(saved.getLines()).isEmpty();
    }

    @Test
    void emptyLineCountsAsNotSubmitted() {
        EvaluationResponse response = service.submit(100L, new EvaluationRequest(Verdict.EQUAL, 60, null, List.of()));
        assertThat(response.lineStatus()).isEqualTo(LineStatus.NOT_SUBMITTED);
    }

    @Test
    void wrongVerdictWithAcceptedLineIsFlaggedForReview() {
        EvaluationResponse response = service.submit(100L, answerWithLine(Verdict.BLACK_BETTER, "d2d4", "d7d5"));

        assertThat(response.correct()).isFalse();
        assertThat(response.lineStatus()).isEqualTo(LineStatus.ACCEPTED);
        assertThat(response.referenceReviewSuggested()).isTrue();
    }

    @Test
    void playerLinesNeverChangeTheReferenceLines() {
        service.submit(100L, answerWithLine(Verdict.WHITE_BETTER, "c2c4"));

        assertThat(sp.getPosition().getReferenceLines()).hasSize(2);
        assertThat(sp.getPosition().getReferenceLines().get(0).uciMoves()).containsExactly("e2e4", "e7e5", "g1f3");
    }
}
