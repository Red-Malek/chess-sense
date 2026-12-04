package com.chesssense.backend;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chesssense.backend.entity.*;
import com.chesssense.backend.repository.*;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** GET /api/progress computes from persisted data and only from the caller's own evaluations. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class ProgressApiTest {

    private static final AtomicInteger SEQ = new AtomicInteger();

    @Autowired WebApplicationContext wac;
    @Autowired UserRepository users;
    @Autowired CategoryRepository categories;
    @Autowired PositionRepository positions;
    @Autowired TrainingSessionRepository sessions;
    @Autowired SessionPositionRepository sessionPositions;
    @Autowired EvaluationRepository evaluations;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(springSecurity()).build();
    }

    private User user() {
        int n = SEQ.incrementAndGet();
        User u = new User();
        u.setUsername("progress" + n);
        u.setEmail("progress" + n + "@example.com");
        u.setPasswordHash("unused");
        return users.saveAndFlush(u);
    }

    private static RequestPostProcessor as(User u) {
        return jwt().jwt(j -> j.subject(String.valueOf(u.getId())))
            .authorities(new SimpleGrantedAuthority("ROLE_PLAYER"));
    }

    private Position position(Category category, Difficulty difficulty) {
        Position p = new Position();
        p.setFen("progress-fen-" + SEQ.incrementAndGet());
        p.setDifficulty(difficulty);
        p.setGamePhase(GamePhase.ENDGAME);
        p.setCorrectVerdict(Verdict.WHITE_BETTER);
        p.setExplanation("x");
        p.setCategories(Set.of(category));
        return positions.saveAndFlush(p);
    }

    /** One session with one answer per (confidence, correct, lineStatus) triple. */
    private void session(User owner, Category category, boolean complete, Object[]... answers) {
        TrainingSession s = new TrainingSession();
        s.setUser(owner);
        s.setRequestedPositionCount(answers.length);
        if (complete) {
            s.setStatus(SessionStatus.COMPLETED);
            s.setCompletedAt(Instant.now());
        }
        sessions.saveAndFlush(s);
        for (int i = 0; i < answers.length; i++) {
            SessionPosition sp = new SessionPosition();
            sp.setTrainingSession(s);
            sp.setPosition(position(category, i % 2 == 0 ? Difficulty.EASY : Difficulty.ADVANCED));
            sp.setOrderIndex(i);
            sessionPositions.saveAndFlush(sp);
            Evaluation e = new Evaluation();
            e.setSessionPosition(sp);
            e.setConfidence(((Integer) answers[i][0]).shortValue());
            e.setUserVerdict((Boolean) answers[i][1] ? Verdict.WHITE_BETTER : Verdict.EQUAL);
            e.setLineStatus((LineStatus) answers[i][2]);
            e.setSecondsSpent(20);
            evaluations.saveAndFlush(e);
        }
    }

    @Test
    void computesTotalsBucketsAndBreakdownsForTheCallerOnly() throws Exception {
        Category category = new Category();
        category.setName("ProgressCat" + SEQ.incrementAndGet());
        categories.saveAndFlush(category);
        User alice = user();
        User bob = user();

        session(alice, category, true,
            new Object[] {80, true, LineStatus.ACCEPTED},
            new Object[] {85, false, LineStatus.NOT_ACCEPTED},
            new Object[] {60, true, LineStatus.NOT_SUBMITTED});
        session(alice, category, false,
            new Object[] {90, true, LineStatus.NOT_SUBMITTED});
        session(bob, category, true,
            new Object[] {50, false, LineStatus.NOT_SUBMITTED});

        mvc.perform(get("/api/progress").with(as(alice)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totals.completedSessions").value(1))
            .andExpect(jsonPath("$.totals.inProgressSessions").value(1))
            .andExpect(jsonPath("$.totals.evaluatedPositions").value(4))
            .andExpect(jsonPath("$.totals.correct").value(3))
            .andExpect(jsonPath("$.totals.accuracy").value(75.0))
            .andExpect(jsonPath("$.totals.averageConfidence").value(78.8))
            .andExpect(jsonPath("$.totals.linesSubmitted").value(2))
            .andExpect(jsonPath("$.totals.linesAccepted").value(1))
            .andExpect(jsonPath("$.totals.lineAcceptanceRate").value(50.0))
            .andExpect(jsonPath("$.totals.calibrationLabel").value("INSUFFICIENT_DATA"))
            .andExpect(jsonPath("$.calibration.length()").value(5))
            .andExpect(jsonPath("$.calibration[3].count").value(2))
            .andExpect(jsonPath("$.calibration[3].averageConfidence").value(82.5))
            .andExpect(jsonPath("$.calibration[3].accuracy").value(50.0))
            .andExpect(jsonPath("$.byCategory[0].count").value(4))
            .andExpect(jsonPath("$.byDifficulty.length()").value(2))
            .andExpect(jsonPath("$.timeline.length()").value(2));

        mvc.perform(get("/api/progress").with(as(bob)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totals.evaluatedPositions").value(1))
            .andExpect(jsonPath("$.totals.correct").value(0));
    }

    @Test
    void newPlayerHasEmptyProgress() throws Exception {
        mvc.perform(get("/api/progress").with(as(user())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totals.evaluatedPositions").value(0))
            .andExpect(jsonPath("$.totals.accuracy").doesNotExist())
            .andExpect(jsonPath("$.timeline.length()").value(0));
    }

    @Test
    void progressRequiresAuthentication() throws Exception {
        mvc.perform(get("/api/progress")).andExpect(status().isUnauthorized());
    }
}
