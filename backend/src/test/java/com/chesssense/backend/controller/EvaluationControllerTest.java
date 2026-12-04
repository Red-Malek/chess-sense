package com.chesssense.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chesssense.backend.dto.EvaluationResponse;
import com.chesssense.backend.entity.LineStatus;
import com.chesssense.backend.entity.Verdict;
import com.chesssense.backend.exception.GlobalExceptionHandler;
import com.chesssense.backend.service.EvaluationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Standalone MockMvc: no Spring context, no database. */
class EvaluationControllerTest {

    private EvaluationService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(EvaluationService.class);
        mvc = MockMvcBuilders.standaloneSetup(new EvaluationController(service))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
    }

    @Test
    void confidenceBelow50IsRejectedBeforeReachingTheService() throws Exception {
        mvc.perform(post("/api/session-positions/1/evaluation")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"verdict\":\"EQUAL\",\"confidence\":49}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.title").value("Validation failed"));
        verifyNoInteractions(service);
    }

    @Test
    void missingVerdictIsRejected() throws Exception {
        mvc.perform(post("/api/session-positions/1/evaluation")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"confidence\":70}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void acceptedSubmissionReturns201WithRevealedReference() throws Exception {
        EvaluationResponse response = new EvaluationResponse(
            1L, 1L, 0, 5L, Verdict.WHITE_BETTER, 80, 20, null,
            Verdict.WHITE_BETTER, true, "Because.", false,
            LineStatus.NOT_SUBMITTED, java.util.List.of(), null, java.util.List.of(), false);
        when(service.submit(eq(1L), any())).thenReturn(response);

        mvc.perform(post("/api/session-positions/1/evaluation")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"verdict\":\"WHITE_BETTER\",\"confidence\":80,\"secondsSpent\":20}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.correctVerdict").value("WHITE_BETTER"))
            .andExpect(jsonPath("$.correct").value(true))
            .andExpect(jsonPath("$.lineStatus").value("NOT_SUBMITTED"));
    }

    @Test
    void lineLongerThan60MovesIsRejectedBeforeReachingTheService() throws Exception {
        String moves = String.join(",", java.util.Collections.nCopies(61, "\"e2e4\""));
        mvc.perform(post("/api/session-positions/1/evaluation")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"verdict\":\"EQUAL\",\"confidence\":70,\"line\":[" + moves + "]}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.line").exists());
        verifyNoInteractions(service);
    }
}
