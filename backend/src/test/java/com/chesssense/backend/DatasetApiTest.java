package com.chesssense.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chesssense.backend.chess.LineValidator;
import com.chesssense.backend.entity.Position;
import com.chesssense.backend.entity.PositionReferenceLine;
import com.chesssense.backend.entity.Verdict;
import com.chesssense.backend.entity.VerificationStatus;
import com.chesssense.backend.repository.PositionRepository;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** The seeded dataset (V11) is complete and consistent, and the import endpoint validates like the tool. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class DatasetApiTest {

    private static final AtomicInteger SEQ = new AtomicInteger();

    @Autowired WebApplicationContext wac;
    @Autowired PositionRepository positions;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(wac)
            .apply(springSecurity())
            .defaultRequest(get("/").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
            .build();
    }

    private List<Position> seeded() {
        return positions.findAll().stream()
            .filter(p -> p.getSource().startsWith("ChessSense curated dataset v1"))
            .toList();
    }

    // ------------------------------------------------------------ seed data (Flyway V11)

    @Test
    void seededDatasetHasThirtyToFortyBalancedPositions() {
        List<Position> seeded = seeded();
        assertThat(seeded).hasSizeBetween(30, 40);
        Map<Verdict, Long> byVerdict = seeded.stream()
            .collect(Collectors.groupingBy(Position::getCorrectVerdict, Collectors.counting()));
        assertThat(byVerdict.keySet()).containsExactlyInAnyOrder(Verdict.values());
        byVerdict.values().forEach(count -> assertThat(count).isGreaterThanOrEqualTo(10));
        Map<String, Long> byCategory = seeded.stream().flatMap(p -> p.getCategories().stream())
            .collect(Collectors.groupingBy(c -> c.getName(), Collectors.counting()));
        assertThat(byCategory.keySet()).contains("Tactical", "Positional", "Defensive", "Technical");
    }

    @Test
    void everySeededPositionHasLegalReferenceLinesAndEngineProvenance() {
        for (Position p : seeded()) {
            assertThat(p.getReferenceLines()).as(p.getFen()).isNotEmpty();
            assertThat(p.getCategories()).as(p.getFen()).isNotEmpty();
            assertThat(p.getExplanation()).as(p.getFen()).hasSizeGreaterThan(40);
            assertThat(p.getVerificationStatus()).isEqualTo(VerificationStatus.ENGINE_CHECKED);
            assertThat(p.getEngineName()).isNotBlank();
            assertThat(p.getEngineDepth()).isPositive();
            assertThat(p.getEngineEvalCp() != null || p.getEngineMate() != null).isTrue();
            for (PositionReferenceLine line : p.getReferenceLines()) {
                List<LineValidator.ValidatedMove> replay = LineValidator.validate(p.getFen(), line.uciMoves());
                assertThat(replay).extracting(LineValidator.ValidatedMove::san)
                    .containsExactlyElementsOf(line.getMoves().stream().map(m -> m.getSanMove()).toList());
            }
        }
    }

    @Test
    void seededReferenceDataIsNeverExposedToPlayers() throws Exception {
        mvc.perform(get("/api/positions").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_PLAYER"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(30)))
            .andExpect(jsonPath("$[*].correctVerdict").isEmpty())
            .andExpect(jsonPath("$[*].referenceLines").isEmpty())
            .andExpect(jsonPath("$[*].provenance").isEmpty());
    }

    // ------------------------------------------------------------ import endpoint

    private static String item(String fen, String lines, String categories) {
        return """
            {"fen":"%s","difficulty":"EASY","gamePhase":"ENDGAME","correctVerdict":"EQUAL",
             "explanation":"Bare kings cannot win.","categories":%s,"referenceLines":%s,
             "provenance":{"source":"Import test","license":"Test data","verificationStatus":"UNVERIFIED"}}
            """.formatted(fen, categories, lines);
    }

    private static String bareKings() {
        return "8/8/8/8/8/8/8/K6k w - - " + SEQ.incrementAndGet() + " 1";
    }

    @Test
    void importCreatesNewPositionsAndSkipsExistingOnes() throws Exception {
        String fen = bareKings();
        String body = "{\"positions\":[" + item(fen, "[{\"moves\":[\"a1a2\"]}]", "[\"technical\"]") + "]}";
        mvc.perform(post("/api/admin/positions/import").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.created").value(1))
            .andExpect(jsonPath("$.skipped").value(0));

        // second time: nothing is overwritten
        mvc.perform(post("/api/admin/positions/import").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.created").value(0))
            .andExpect(jsonPath("$.skippedFens[0]").value(fen));

        Position stored = positions.findAll().stream().filter(p -> p.getFen().equals(fen)).findFirst().orElseThrow();
        assertThat(stored.getSource()).isEqualTo("Import test");
        assertThat(stored.getVerificationStatus()).isEqualTo(VerificationStatus.UNVERIFIED);
        assertThat(stored.getReferenceLines()).hasSize(1);
    }

    @Test
    void importIsAllOrNothingAndListsEveryProblem() throws Exception {
        String good = bareKings();
        String body = "{\"positions\":["
            + item(good, "[{\"moves\":[\"a1a2\"]}]", "[\"Technical\"]") + ","
            + item(bareKings(), "[{\"moves\":[\"a1a5\"]}]", "[\"Technical\"]") + ","
            + item(bareKings(), "[{\"moves\":[\"a1a2\"]}]", "[\"Nonsense\"]") + ","
            + item(good, "[{\"moves\":[\"a1b1\"]}]", "[\"Technical\"]") + "]}";
        mvc.perform(post("/api/admin/positions/import").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.problems.length()").value(3))
            .andExpect(jsonPath("$.problems[0]").value(org.hamcrest.Matchers.startsWith("Item 2: Reference line 1")))
            .andExpect(jsonPath("$.problems[1]").value(org.hamcrest.Matchers.containsString("unknown category")))
            .andExpect(jsonPath("$.problems[2]").value(org.hamcrest.Matchers.containsString("duplicate FEN")));
        assertThat(positions.existsByFen(good)).isFalse();
    }

    @Test
    void importIsForAdministratorsOnly() throws Exception {
        String body = "{\"positions\":[" + item(bareKings(), "[{\"moves\":[\"a1a2\"]}]", "[\"Technical\"]") + "]}";
        mvc.perform(post("/api/admin/positions/import")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_PLAYER")))
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isForbidden());
    }

    @Test
    void adminViewShowsProvenance() throws Exception {
        Position any = seeded().get(0);
        mvc.perform(get("/api/admin/positions/{id}", any.getId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.provenance.verificationStatus").value("ENGINE_CHECKED"))
            .andExpect(jsonPath("$.provenance.engineName").isNotEmpty());
    }
}
