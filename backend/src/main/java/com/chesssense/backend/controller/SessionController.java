package com.chesssense.backend.controller;

import com.chesssense.backend.dto.EvaluationResponse;
import com.chesssense.backend.dto.SessionCreateRequest;
import com.chesssense.backend.dto.SessionPositionResponse;
import com.chesssense.backend.dto.SessionResponse;
import com.chesssense.backend.service.EvaluationService;
import com.chesssense.backend.service.SessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sessions")
@Tag(name = "Sessions", description = "Training sessions of the current player")
public class SessionController {

    private final SessionService sessions;
    private final EvaluationService evaluations;

    public SessionController(SessionService sessions, EvaluationService evaluations) {
        this.sessions = sessions;
        this.evaluations = evaluations;
    }

    @Operation(summary = "Create a session from filters and a length",
        description = "Selects distinct random positions and stores them in a fixed order. "
            + "A request larger than the eligible pool is rejected, never shortened.")
    @ApiResponse(responseCode = "201", description = "Session created")
    @ApiResponse(responseCode = "400", description = "Invalid request or more positions requested than available")
    @PostMapping
    public ResponseEntity<SessionResponse> create(@Valid @RequestBody SessionCreateRequest request) {
        SessionResponse created = sessions.create(request);
        return ResponseEntity.created(URI.create("/api/sessions/" + created.id())).body(created);
    }

    @Operation(summary = "List the current player's sessions, newest first")
    @GetMapping
    public List<SessionResponse> list() {
        return sessions.list();
    }

    @Operation(summary = "Get one session")
    @ApiResponse(responseCode = "200", description = "Session found")
    @ApiResponse(responseCode = "404", description = "No such session for this player")
    @GetMapping("/{id}")
    public SessionResponse get(@PathVariable Long id) {
        return sessions.get(id);
    }

    @Operation(summary = "Get a position of the session by 0-based order index",
        description = "Never contains a verdict or explanation.")
    @ApiResponse(responseCode = "404", description = "No such session or index")
    @GetMapping("/{id}/positions/{orderIndex}")
    public SessionPositionResponse position(@PathVariable Long id, @PathVariable int orderIndex) {
        return sessions.getPosition(id, orderIndex);
    }

    @Operation(summary = "Submitted answers with revealed reference answers, in session order")
    @GetMapping("/{id}/evaluations")
    public List<EvaluationResponse> evaluations(@PathVariable Long id) {
        return evaluations.listForSession(id);
    }

    @Operation(summary = "Mark the session completed (all positions must be answered)")
    @ApiResponse(responseCode = "200", description = "Session completed")
    @ApiResponse(responseCode = "409", description = "Some positions are still unanswered")
    @PostMapping("/{id}/complete")
    public SessionResponse complete(@PathVariable Long id) {
        return sessions.complete(id);
    }

    @Operation(summary = "End a session early",
        description = "Marks an unfinished session as ABANDONED so the player can start over. "
            + "Answers already given are kept; no more answers are accepted for this session.")
    @ApiResponse(responseCode = "200", description = "Session ended (also when it was already ended)")
    @ApiResponse(responseCode = "404", description = "No such session for this player")
    @ApiResponse(responseCode = "409", description = "The session is already completed")
    @PostMapping("/{id}/abandon")
    public SessionResponse abandon(@PathVariable Long id) {
        return sessions.abandon(id);
    }
}
