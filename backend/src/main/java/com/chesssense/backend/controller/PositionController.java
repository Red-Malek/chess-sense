package com.chesssense.backend.controller;

import com.chesssense.backend.dto.PositionPlayResponse;
import com.chesssense.backend.service.PositionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/positions")
@Tag(name = "Positions", description = "Player view of positions. Never contains verdicts or explanations.")
public class PositionController {

    private final PositionService service;

    public PositionController(PositionService service) {
        this.service = service;
    }

    @Operation(summary = "List positions without reference answers")
    @GetMapping
    public List<PositionPlayResponse> list() {
        return service.listForPlay();
    }

    @Operation(summary = "Get one position without its reference answer")
    @ApiResponse(responseCode = "200", description = "Position found")
    @ApiResponse(responseCode = "404", description = "No position with this id")
    @GetMapping("/{id}")
    public PositionPlayResponse get(@PathVariable Long id) {
        return service.getForPlay(id);
    }
}
