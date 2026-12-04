package com.chesssense.backend;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chesssense.backend.entity.User;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/**
 * End-to-end: reference lines belong to the position, the player's line belongs to the
 * evaluation, and nothing of the reference is visible before the answer is accepted.
 */
@SpringBootTest(properties = "POSTGRES_PASSWORD=unused-in-tests")
@Import(TestcontainersConfiguration.class)
@Transactional
class ReferenceLineFlowApiTest {

    private static final AtomicInteger SEQ = new AtomicInteger();
    /** Italian-style position after 1.e4 e5 2.Nf3 Nc6 3.Bc4, Black to move. */
    private static final String FEN_PREFIX = "r1bqkbnr/pppp1ppp/2n5/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R b KQkq - ";

    @Autowired WebApplicationContext wac;
    @Autowired UserRepository users;

    MockMvc mvc;
    User player;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(springSecurity()).build();
        int n = SEQ.incrementAndGet();
        User u = new User();
        u.setUsername("flowplayer" + n);
        u.setEmail("flowplayer" + n + "@example.com");
        u.setPasswordHash("unused");
        player = users.saveAndFlush(u);
    }

    /** A request authenticated as the test player (JWT subject = user id). */
    protected MockHttpServletRequestBuilder asPlayer(MockHttpServletRequestBuilder request) {
        return request.with(jwt().jwt(j -> j.subject(String.valueOf(player.getId())))
            .authorities(new SimpleGrantedAuthority("ROLE_PLAYER")));
    }

    protected MockHttpServletRequestBuilder asAdmin(MockHttpServletRequestBuilder request) {
        return request.with(jwt().jwt(j -> j.subject("0")).authorities(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    private static long id(MvcResult result, String path) throws Exception {
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), path)).longValue();
    }

    /** Creates a position with two reference lines in its own category and a 1-position session on it. */
    private long newSessionPositionId() throws Exception {
        int n = SEQ.incrementAndGet();
        long categoryId = id(mvc.perform(asAdmin(post("/api/admin/categories"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Flow" + n + "\"}"))
            .andExpect(status().isCreated()).andReturn(), "$.id");

        String position = """
            {"fen":"%s","difficulty":"INTERMEDIATE","gamePhase":"OPENING","correctVerdict":"EQUAL",
             "explanation":"Normal Italian position.","categoryIds":[%d],
             "referenceLines":[{"moves":["g8f6","d2d3"],"comment":"Two Knights"},
                               {"moves":["f8c5","c2c3"]}]}
            """.formatted(FEN_PREFIX + "3 " + (n + 3), categoryId);
        mvc.perform(asAdmin(post("/api/admin/positions")).contentType(MediaType.APPLICATION_JSON).content(position))
            .andExpect(status().isCreated());

        long sessionId = id(mvc.perform(asPlayer(post("/api/sessions"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryIds\":[" + categoryId + "],\"count\":1}"))
            .andExpect(status().isCreated())
            // the session remembers its configuration
            .andExpect(jsonPath("$.configuration.categories[0].id").value((int) categoryId))
            .andExpect(jsonPath("$.configuration.difficulty").doesNotExist())
            .andReturn(), "$.id");

        return id(mvc.perform(asPlayer(get("/api/sessions/{id}/positions/0", sessionId)))
            .andExpect(status().isOk())
            // 7. reference data is not exposed before submission
            .andExpect(jsonPath("$.position.correctVerdict").doesNotExist())
            .andExpect(jsonPath("$.position.explanation").doesNotExist())
            .andExpect(jsonPath("$.position.referenceLines").doesNotExist())
            .andExpect(jsonPath("$.referenceLines").doesNotExist())
            .andReturn(), "$.sessionPositionId");
    }

    private org.springframework.test.web.servlet.ResultActions submit(long spId, String verdict, String line)
        throws Exception {
        String body = "{\"verdict\":\"" + verdict + "\",\"confidence\":70"
            + (line == null ? "" : ",\"line\":" + line) + "}";
        return mvc.perform(asPlayer(post("/api/session-positions/{id}/evaluation", spId))
            .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void lineMatchingTheFirstReferenceLineIsAccepted() throws Exception {
        submit(newSessionPositionId(), "EQUAL", "[\"g8f6\",\"d2d3\"]")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.correct").value(true))
            .andExpect(jsonPath("$.lineStatus").value("ACCEPTED"))
            .andExpect(jsonPath("$.matchedReferenceLineIndex").value(0))
            .andExpect(jsonPath("$.submittedLine[0].san").value("Nf6"))
            .andExpect(jsonPath("$.referenceLines.length()").value(2))
            .andExpect(jsonPath("$.referenceLines[0].comment").value("Two Knights"));
    }

    @Test
    void lineMatchingAnotherReferenceLineIsAccepted() throws Exception {
        submit(newSessionPositionId(), "EQUAL", "[\"f8c5\",\"c2c3\"]")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.lineStatus").value("ACCEPTED"))
            .andExpect(jsonPath("$.matchedReferenceLineIndex").value(1));
    }

    @Test
    void legalLineMatchingNoReferenceIsNotAccepted() throws Exception {
        submit(newSessionPositionId(), "EQUAL", "[\"f8e7\"]")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.correct").value(true))
            .andExpect(jsonPath("$.lineStatus").value("NOT_ACCEPTED"))
            .andExpect(jsonPath("$.matchedReferenceLineIndex").doesNotExist());
    }

    @Test
    void illegalLineIsRejectedAndTheAnswerIsNotStored() throws Exception {
        long spId = newSessionPositionId();
        submit(spId, "EQUAL", "[\"g8f6\",\"g8f6\"]")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Move 2")));
        // the position can still be answered afterwards
        submit(spId, "EQUAL", null).andExpect(status().isCreated());
    }

    @Test
    void missingLineIsRecordedAsNotSubmitted() throws Exception {
        submit(newSessionPositionId(), "WHITE_BETTER", null)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.correct").value(false))
            .andExpect(jsonPath("$.lineStatus").value("NOT_SUBMITTED"))
            .andExpect(jsonPath("$.submittedLine.length()").value(0));
    }

    @Test
    void wrongVerdictWithAcceptedLineAppearsInTheReviewQueue() throws Exception {
        submit(newSessionPositionId(), "BLACK_BETTER", "[\"g8f6\",\"d2d3\"]")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.referenceReviewSuggested").value(true));
        mvc.perform(asAdmin(get("/api/admin/reference-review")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].userVerdict").value("BLACK_BETTER"))
            .andExpect(jsonPath("$[0].referenceVerdict").value("EQUAL"));
    }
}
