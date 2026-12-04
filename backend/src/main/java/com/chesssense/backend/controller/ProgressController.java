package com.chesssense.backend.controller;

import com.chesssense.backend.dto.ProgressResponse;
import com.chesssense.backend.service.ProgressService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/progress")
@Tag(name = "Progress", description = "Accuracy and confidence-calibration statistics of the current player")
public class ProgressController {

    private final ProgressService progress;

    public ProgressController(ProgressService progress) {
        this.progress = progress;
    }

    @Operation(summary = "Progress and calibration of the signed-in player",
        description = "Totals, calibration buckets (50-59 ... 90-100), breakdowns by category, difficulty and "
            + "game phase, and one point per session. Groups below the minimum sample size get the label "
            + "INSUFFICIENT_DATA instead of a verdict.")
    @GetMapping
    public ProgressResponse get() {
        return progress.progress();
    }
}
