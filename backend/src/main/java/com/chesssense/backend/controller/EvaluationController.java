package com.chesssense.backend.controller;

import com.chesssense.backend.dto.EvaluationRequest;
import com.chesssense.backend.dto.EvaluationResponse;
import com.chesssense.backend.service.EvaluationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/session-positions")
@Tag(name = "Evaluations", description = "Submitting answers")
public class EvaluationController {

    private final EvaluationService service;

    public EvaluationController(EvaluationService service) {
        this.service = service;
    }

    @Operation(summary = "Submit the answer for one session position",
        description = "Accepted at most once per position. The reference verdict and explanation "
            + "are revealed only in this accepted response.")
    @ApiResponse(responseCode = "201", description = "Answer accepted, reference revealed")
    @ApiResponse(responseCode = "400", description = "Invalid verdict or confidence outside 50-100")
    @ApiResponse(responseCode = "404", description = "No such session position for this player")
    @ApiResponse(responseCode = "409", description = "Position already answered")
    @PostMapping("/{id}/evaluation")
    @ResponseStatus(HttpStatus.CREATED)
    public EvaluationResponse submit(@PathVariable Long id, @Valid @RequestBody EvaluationRequest request) {
        return service.submit(id, request);
    }
}
