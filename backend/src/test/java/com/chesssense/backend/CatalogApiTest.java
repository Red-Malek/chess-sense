package com.chesssense.backend;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chesssense.backend.entity.SessionPosition;
import com.chesssense.backend.entity.TrainingSession;
import com.chesssense.backend.entity.User;
import com.chesssense.backend.repository.PositionRepository;
import com.chesssense.backend.repository.SessionPositionRepository;
import com.chesssense.backend.repository.TrainingSessionRepository;
import com.chesssense.backend.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** End-to-end tests of the category and position endpoints against a real PostgreSQL, as an administrator. */
@SpringBootTest(properties = "POSTGRES_PASSWORD=unused-in-tests")
@Import(TestcontainersConfiguration.class)
@Transactional
class CatalogApiTest {

    private static final AtomicInteger SEQ = new AtomicInteger();

    @Autowired WebApplicationContext wac;
    @Autowired UserRepository users;
    @Autowired TrainingSessionRepository sessions;
    @Autowired SessionPositionRepository sessionPositions;
    @Autowired PositionRepository positions;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        // every request runs through the real security filter chain as an administrator
        mvc = MockMvcBuilders.webAppContextSetup(wac)
            .apply(springSecurity())
            .defaultRequest(get("/").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
            .build();
    }

    // ------------------------------------------------------------ helpers

    private static String uniqueFen() {
        return "8/8/8/8/8/8/8/K6k w - - " + SEQ.incrementAndGet() + " 1";
    }

    private static String categoryJson(String name) {
        return "{\"name\":\"%s\",\"description\":\"test\"}".formatted(name);
    }

    private static String positionJson(String fen, String verdict, Long... categoryIds) {
        return positionJson(fen, verdict, "[{\"moves\":[\"a1a2\"]}]", categoryIds);
    }

    /** The test FENs put the white king on a1 and the black king on h1, so a1a2 is always legal. */
    private static String positionJson(String fen, String verdict, String referenceLines, Long... categoryIds) {
        String ids = String.join(",", java.util.Arrays.stream(categoryIds).map(String::valueOf).toList());
        return """
            {"fen":"%s","difficulty":"EASY","gamePhase":"ENDGAME","correctVerdict":"%s",
             "explanation":"Test explanation","categoryIds":[%s],"referenceLines":%s}
            """.formatted(fen, verdict, ids, referenceLines);
    }

    private static long idOf(MvcResult result) throws Exception {
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    private long createCategory(String name) throws Exception {
        return idOf(mvc.perform(post("/api/admin/categories")
                .contentType(MediaType.APPLICATION_JSON).content(categoryJson(name)))
            .andExpect(status().isCreated()).andReturn());
    }

    private long createPosition(String fen, long categoryId) throws Exception {
        return idOf(mvc.perform(post("/api/admin/positions")
                .contentType(MediaType.APPLICATION_JSON).content(positionJson(fen, "EQUAL", categoryId)))
            .andExpect(status().isCreated()).andReturn());
    }

    // ------------------------------------------------------------ categories

    @Test
    void createdCategoryCanBeReadBack() throws Exception {
        String name = "Cat" + SEQ.incrementAndGet();
        mvc.perform(post("/api/admin/categories")
                .contentType(MediaType.APPLICATION_JSON).content(categoryJson(name)))
            .andExpect(status().isCreated())
            .andExpect(header().exists("Location"))
            .andExpect(jsonPath("$.name").value(name));

        mvc.perform(get("/api/categories"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.name=='" + name + "')]").exists());
    }

    @Test
    void blankCategoryNameIsRejected() throws Exception {
        mvc.perform(post("/api/admin/categories")
                .contentType(MediaType.APPLICATION_JSON).content(categoryJson("  ")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.name").exists());
    }

    @Test
    void duplicateCategoryNameIgnoringCaseIsRejected() throws Exception {
        String name = "Dup" + SEQ.incrementAndGet();
        createCategory(name);
        mvc.perform(post("/api/admin/categories")
                .contentType(MediaType.APPLICATION_JSON).content(categoryJson(name.toLowerCase())))
            .andExpect(status().isConflict());
    }

    @Test
    void categoryCanBeUpdatedAndUnknownIdReturns404() throws Exception {
        long id = createCategory("Upd" + SEQ.incrementAndGet());
        mvc.perform(put("/api/admin/categories/{id}", id)
                .contentType(MediaType.APPLICATION_JSON).content(categoryJson("Renamed" + id)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Renamed" + id));

        mvc.perform(put("/api/admin/categories/{id}", 999_999)
                .contentType(MediaType.APPLICATION_JSON).content(categoryJson("Nope")))
            .andExpect(status().isNotFound());
    }

    @Test
    void unusedCategoryCanBeDeleted() throws Exception {
        long id = createCategory("Del" + SEQ.incrementAndGet());
        mvc.perform(delete("/api/admin/categories/{id}", id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/categories/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void categoryUsedByAPositionCannotBeDeleted() throws Exception {
        long categoryId = createCategory("Used" + SEQ.incrementAndGet());
        createPosition(uniqueFen(), categoryId);
        mvc.perform(delete("/api/admin/categories/{id}", categoryId)).andExpect(status().isConflict());
    }

    // ------------------------------------------------------------ positions

    @Test
    void adminSeesTheVerdictButPlayersDoNot() throws Exception {
        long categoryId = createCategory("Vis" + SEQ.incrementAndGet());
        String fen = uniqueFen();
        long id = idOf(mvc.perform(post("/api/admin/positions")
                .contentType(MediaType.APPLICATION_JSON).content(positionJson(fen, "WHITE_BETTER", categoryId)))
            .andExpect(status().isCreated())
            .andExpect(header().exists("Location"))
            .andExpect(jsonPath("$.correctVerdict").value("WHITE_BETTER"))
            .andExpect(jsonPath("$.explanation").value("Test explanation"))
            .andExpect(jsonPath("$.referenceLines[0].moves[0].uci").value("a1a2"))
            .andExpect(jsonPath("$.referenceLines[0].moves[0].san").value("Ka2"))
            .andReturn());

        mvc.perform(get("/api/admin/positions/{id}", id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.correctVerdict").value("WHITE_BETTER"));

        mvc.perform(get("/api/positions/{id}", id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fen").value(fen))
            .andExpect(jsonPath("$.correctVerdict").doesNotExist())
            .andExpect(jsonPath("$.explanation").doesNotExist())
            .andExpect(jsonPath("$.referenceLines").doesNotExist());

        mvc.perform(get("/api/positions"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].correctVerdict").isEmpty())
            .andExpect(jsonPath("$[*].explanation").isEmpty());
    }

    @Test
    void invalidFenIsRejected() throws Exception {
        long categoryId = createCategory("Fen" + SEQ.incrementAndGet());
        mvc.perform(post("/api/admin/positions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(positionJson("this is not a fen", "EQUAL", categoryId)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.fen").exists());
    }

    @Test
    void positionNeedsAtLeastOneExistingCategory() throws Exception {
        mvc.perform(post("/api/admin/positions")
                .contentType(MediaType.APPLICATION_JSON).content(positionJson(uniqueFen(), "EQUAL")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.categoryIds").exists());

        mvc.perform(post("/api/admin/positions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(positionJson(uniqueFen(), "EQUAL", 999_999L)))
            .andExpect(status().isBadRequest());
    }

    @Test
    void invalidEnumValueIsRejected() throws Exception {
        long categoryId = createCategory("Enum" + SEQ.incrementAndGet());
        mvc.perform(post("/api/admin/positions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(positionJson(uniqueFen(), "MAYBE", categoryId)))
            .andExpect(status().isBadRequest());
    }

    @Test
    void positionNeedsAtLeastOneReferenceLine() throws Exception {
        long categoryId = createCategory("Nol" + SEQ.incrementAndGet());
        mvc.perform(post("/api/admin/positions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(positionJson(uniqueFen(), "EQUAL", "[]", categoryId)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.referenceLines").exists());
    }

    @Test
    void illegalReferenceLineIsRejectedWithItsNumber() throws Exception {
        long categoryId = createCategory("Ill" + SEQ.incrementAndGet());
        mvc.perform(post("/api/admin/positions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(positionJson(uniqueFen(), "EQUAL",
                    "[{\"moves\":[\"a1a2\"]},{\"moves\":[\"a1a3\"]}]", categoryId)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Reference line 2")));
    }

    @Test
    void duplicateReferenceLinesAreRejected() throws Exception {
        long categoryId = createCategory("Dupl" + SEQ.incrementAndGet());
        mvc.perform(post("/api/admin/positions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(positionJson(uniqueFen(), "EQUAL",
                    "[{\"moves\":[\"a1a2\"]},{\"moves\":[\"A1A2\"]}]", categoryId)))
            .andExpect(status().isBadRequest());
    }

    @Test
    void referenceLinesCanBeReplaced() throws Exception {
        long categoryId = createCategory("Repl" + SEQ.incrementAndGet());
        String fen = uniqueFen();
        long id = createPosition(fen, categoryId);
        mvc.perform(put("/api/admin/positions/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(positionJson(fen, "EQUAL",
                    "[{\"moves\":[\"a1b1\"]},{\"moves\":[\"a1a2\",\"h1g1\"]}]", categoryId)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.referenceLines.length()").value(2))
            .andExpect(jsonPath("$.referenceLines[0].moves[0].san").value("Kb1"))
            .andExpect(jsonPath("$.referenceLines[1].moves[1].san").value("Kg1"));
    }

    @Test
    void duplicateFenIsRejected() throws Exception {
        long categoryId = createCategory("Dupf" + SEQ.incrementAndGet());
        String fen = uniqueFen();
        createPosition(fen, categoryId);
        mvc.perform(post("/api/admin/positions")
                .contentType(MediaType.APPLICATION_JSON).content(positionJson(fen, "EQUAL", categoryId)))
            .andExpect(status().isConflict());
    }

    @Test
    void positionCanBeUpdated() throws Exception {
        long categoryId = createCategory("Updp" + SEQ.incrementAndGet());
        long id = createPosition(uniqueFen(), categoryId);
        mvc.perform(put("/api/admin/positions/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(positionJson(uniqueFen(), "BLACK_BETTER", categoryId)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.correctVerdict").value("BLACK_BETTER"));

        mvc.perform(put("/api/admin/positions/{id}", 999_999)
                .contentType(MediaType.APPLICATION_JSON)
                .content(positionJson(uniqueFen(), "EQUAL", categoryId)))
            .andExpect(status().isNotFound());
    }

    @Test
    void positionCanBeDeletedWhenUnused() throws Exception {
        long categoryId = createCategory("Delp" + SEQ.incrementAndGet());
        long id = createPosition(uniqueFen(), categoryId);
        mvc.perform(delete("/api/admin/positions/{id}", id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/positions/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void positionInASessionCannotBeDeleted() throws Exception {
        long categoryId = createCategory("Sess" + SEQ.incrementAndGet());
        long id = createPosition(uniqueFen(), categoryId);

        User user = new User();
        user.setUsername("u" + SEQ.incrementAndGet());
        user.setEmail("u" + SEQ.get() + "@example.com");
        user.setPasswordHash("hash");
        users.saveAndFlush(user);

        TrainingSession session = new TrainingSession();
        session.setUser(user);
        session.setRequestedPositionCount(1);
        sessions.saveAndFlush(session);

        SessionPosition sp = new SessionPosition();
        sp.setTrainingSession(session);
        sp.setPosition(positions.findById(id).orElseThrow());
        sp.setOrderIndex(0);
        sessionPositions.saveAndFlush(sp);

        mvc.perform(delete("/api/admin/positions/{id}", id)).andExpect(status().isConflict());
    }
}
