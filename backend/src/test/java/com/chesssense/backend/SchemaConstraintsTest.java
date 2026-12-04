package com.chesssense.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chesssense.backend.entity.*;
import com.chesssense.backend.repository.*;
import jakarta.persistence.EntityManager;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

/**
 * Proves that the Flyway schema (V1-V4) enforces the constraints from the architecture
 * document and that the JPA mappings match it. Each test rolls back.
 */
@SpringBootTest(properties = "POSTGRES_PASSWORD=unused-in-tests")
@Import(TestcontainersConfiguration.class)
@Transactional
class SchemaConstraintsTest {

    private static final AtomicInteger SEQ = new AtomicInteger();

    @Autowired UserRepository users;
    @Autowired PositionRepository positions;
    @Autowired CategoryRepository categories;
    @Autowired TrainingSessionRepository sessions;
    @Autowired SessionPositionRepository sessionPositions;
    @Autowired EvaluationRepository evaluations;
    @Autowired EntityManager em;

    // ------------------------------------------------------------ helpers

    private User newUser(String email) {
        User u = new User();
        u.setUsername("user" + SEQ.incrementAndGet());
        u.setEmail(email);
        u.setPasswordHash("hash");
        return users.saveAndFlush(u);
    }

    private Position newPosition(String fen) {
        Position p = new Position();
        p.setFen(fen);
        p.setDifficulty(Difficulty.EASY);
        p.setGamePhase(GamePhase.MIDDLEGAME);
        p.setCorrectVerdict(Verdict.EQUAL);
        p.setExplanation("test explanation");
        return positions.saveAndFlush(p);
    }

    private Position newPosition() {
        return newPosition("fen-" + SEQ.incrementAndGet());
    }

    private TrainingSession newSession() {
        TrainingSession s = new TrainingSession();
        s.setUser(newUser("player" + SEQ.incrementAndGet() + "@example.com"));
        s.setRequestedPositionCount(5);
        return sessions.saveAndFlush(s);
    }

    private SessionPosition newSessionPosition(TrainingSession s, Position p, int orderIndex) {
        SessionPosition sp = new SessionPosition();
        sp.setTrainingSession(s);
        sp.setPosition(p);
        sp.setOrderIndex(orderIndex);
        return sessionPositions.saveAndFlush(sp);
    }

    private Evaluation evaluationFor(SessionPosition sp, int confidence) {
        Evaluation e = new Evaluation();
        e.setSessionPosition(sp);
        e.setUserVerdict(Verdict.WHITE_BETTER);
        e.setConfidence((short) confidence);
        return e;
    }

    private SubmittedMove move(int ply, String uci, String san) {
        SubmittedMove m = new SubmittedMove();
        m.setPlyIndex(ply);
        m.setUciMove(uci);
        m.setSanMove(san);
        return m;
    }

    // ------------------------------------------------------------ users / positions

    @Test
    void emailMustBeUniqueIgnoringCase() {
        newUser("Player@Example.com");
        assertThatThrownBy(() -> newUser("player@example.com"))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void fenMustBeUnique() {
        newPosition("same-fen");
        assertThatThrownBy(() -> newPosition("same-fen"))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void positionKeepsItsCategories() {
        Category c = new Category();
        String name = "TestCat" + SEQ.incrementAndGet();
        c.setName(name);
        c = categories.saveAndFlush(c);

        Position p = new Position();
        p.setFen("fen-with-category");
        p.setDifficulty(Difficulty.ADVANCED);
        p.setGamePhase(GamePhase.ENDGAME);
        p.setCorrectVerdict(Verdict.BLACK_BETTER);
        p.setExplanation("x");
        p.setCategories(Set.of(c));
        Long id = positions.saveAndFlush(p).getId();

        em.clear();
        assertThat(positions.findById(id).orElseThrow().getCategories())
            .extracting(Category::getName)
            .containsExactly(name);
    }

    // ------------------------------------------------------------ session composition

    @Test
    void samePositionCannotAppearTwiceInOneSession() {
        TrainingSession s = newSession();
        Position p = newPosition();
        newSessionPosition(s, p, 0);
        assertThatThrownBy(() -> newSessionPosition(s, p, 1))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void orderIndexCannotRepeatInOneSession() {
        TrainingSession s = newSession();
        newSessionPosition(s, newPosition(), 0);
        assertThatThrownBy(() -> newSessionPosition(s, newPosition(), 0))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ------------------------------------------------------------ evaluations

    @Test
    void onlyOneEvaluationPerSessionPosition() {
        SessionPosition sp = newSessionPosition(newSession(), newPosition(), 0);
        evaluations.saveAndFlush(evaluationFor(sp, 70));
        assertThatThrownBy(() -> evaluations.saveAndFlush(evaluationFor(sp, 80)))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 49, 101})
    void confidenceMustBeBetween50And100(int confidence) {
        SessionPosition sp = newSessionPosition(newSession(), newPosition(), 0);
        assertThatThrownBy(() -> evaluations.saveAndFlush(evaluationFor(sp, confidence)))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {50, 75, 100})
    void confidenceBoundsAreAccepted(int confidence) {
        SessionPosition sp = newSessionPosition(newSession(), newPosition(), 0);
        Evaluation saved = evaluations.saveAndFlush(evaluationFor(sp, confidence));
        assertThat(saved.getId()).isNotNull();
    }

    // ------------------------------------------------------------ submitted lines and moves

    @Test
    void linesAndMovesPersistInOrder() {
        SessionPosition sp = newSessionPosition(newSession(), newPosition(), 0);
        Evaluation e = evaluationFor(sp, 80);

        SubmittedLine line = new SubmittedLine();
        line.setVariationIndex(0);
        line.setComment("main idea");
        // added out of order on purpose: the mapping must return them by plyIndex
        line.addMove(move(1, "e7e5", "e5"));
        line.addMove(move(0, "e2e4", "e4"));
        e.addLine(line);

        Long id = evaluations.saveAndFlush(e).getId();
        em.clear();

        Evaluation loaded = evaluations.findById(id).orElseThrow();
        assertThat(loaded.getLines()).hasSize(1);
        assertThat(loaded.getLines().get(0).getMoves())
            .extracting(SubmittedMove::getUciMove)
            .containsExactly("e2e4", "e7e5");
    }

    @Test
    void plyIndexCannotRepeatInOneLine() {
        SessionPosition sp = newSessionPosition(newSession(), newPosition(), 0);
        Evaluation e = evaluationFor(sp, 80);
        SubmittedLine line = new SubmittedLine();
        line.setVariationIndex(0);
        line.addMove(move(0, "e2e4", "e4"));
        line.addMove(move(0, "d2d4", "d4"));
        e.addLine(line);

        assertThatThrownBy(() -> evaluations.saveAndFlush(e))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void variationIndexCannotRepeatInOneEvaluation() {
        SessionPosition sp = newSessionPosition(newSession(), newPosition(), 0);
        Evaluation e = evaluationFor(sp, 80);
        for (int i = 0; i < 2; i++) {
            SubmittedLine line = new SubmittedLine();
            line.setVariationIndex(0);
            line.addMove(move(0, "e2e4", "e4"));
            e.addLine(line);
        }
        assertThatThrownBy(() -> evaluations.saveAndFlush(e))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ------------------------------------------------------------ reference lines (V8)

    private PositionReferenceLine referenceLine(int index, String uci, String san) {
        PositionReferenceLine line = new PositionReferenceLine();
        line.setLineIndex(index);
        PositionReferenceMove m = new PositionReferenceMove();
        m.setPlyIndex(0);
        m.setUciMove(uci);
        m.setSanMove(san);
        line.addMove(m);
        return line;
    }

    @Test
    void referenceLinesPersistWithTheirPosition() {
        Position p = newPosition();
        p.addReferenceLine(referenceLine(0, "e2e4", "e4"));
        p.addReferenceLine(referenceLine(1, "d2d4", "d4"));
        Long id = positions.saveAndFlush(p).getId();
        em.clear();

        assertThat(positions.findById(id).orElseThrow().getReferenceLines())
            .extracting(PositionReferenceLine::uciMoves)
            .containsExactly(java.util.List.of("e2e4"), java.util.List.of("d2d4"));
    }

    @Test
    void referenceLineIndexCannotRepeatForOnePosition() {
        Position p = newPosition();
        p.addReferenceLine(referenceLine(0, "e2e4", "e4"));
        p.addReferenceLine(referenceLine(0, "d2d4", "d4"));
        assertThatThrownBy(() -> positions.saveAndFlush(p))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void newEvaluationsDefaultToNotSubmitted() {
        SessionPosition sp = newSessionPosition(newSession(), newPosition(), 0);
        Evaluation saved = evaluations.saveAndFlush(evaluationFor(sp, 70));
        assertThat(saved.getLineStatus()).isEqualTo(LineStatus.NOT_SUBMITTED);
    }

    @Test
    void aMatchedReferenceLineRequiresAcceptedStatus() {
        Position p = newPosition();
        p.addReferenceLine(referenceLine(0, "e2e4", "e4"));
        positions.saveAndFlush(p);
        SessionPosition sp = newSessionPosition(newSession(), p, 0);

        Evaluation e = evaluationFor(sp, 70);
        e.setLineStatus(LineStatus.NOT_ACCEPTED);
        e.setMatchedReferenceLine(p.getReferenceLines().get(0));
        assertThatThrownBy(() -> evaluations.saveAndFlush(e))
            .isInstanceOf(DataIntegrityViolationException.class);
    }
}
