package com.chesssense.backend.controller;

import com.chesssense.backend.dto.ReferenceReviewItem;
import com.chesssense.backend.service.EvaluationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Quality control of the reference data. */
@RestController
@RequestMapping("/api/admin/reference-review")
@Tag(name = "Reference review (admin)", description = "Evaluations that hint at inconsistent reference data")
public class AdminReviewController {

    private final EvaluationService evaluations;

    public AdminReviewController(EvaluationService evaluations) {
        this.evaluations = evaluations;
    }

    @Operation(summary = "Wrong verdicts whose calculation line matched an accepted reference line",
        description = "A player who plays an accepted reference line but reaches a different verdict may "
            + "have found an inconsistency between the reference verdict and its lines.")
    @GetMapping
    public List<ReferenceReviewItem> queue() {
        return evaluations.referenceReviewQueue();
    }
}
