package com.chesssense.backend.dto;

import com.chesssense.backend.entity.Difficulty;
import com.chesssense.backend.entity.GamePhase;
import com.chesssense.backend.entity.Verdict;
import com.chesssense.backend.validation.ValidFen;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;

@Schema(description = "One position of an import file; categories are given by name")
public record PositionImportItem(
    @NotBlank @Size(max = 100) @ValidFen String fen,
    @NotNull Difficulty difficulty,
    @NotNull GamePhase gamePhase,
    @NotNull Verdict correctVerdict,
    @NotBlank @Size(max = 2000) String explanation,
    @Schema(example = "[\"Tactical\", \"Positional\"]") @NotEmpty Set<@NotBlank String> categories,
    @NotEmpty @Size(max = 10) List<@Valid ReferenceLineRequest> referenceLines,
    @NotNull @Valid ProvenanceRequest provenance) {
}
