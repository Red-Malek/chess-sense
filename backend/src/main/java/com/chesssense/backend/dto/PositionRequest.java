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

@Schema(description = "Data to create or replace a curated position (administrators only)")
public record PositionRequest(
    @Schema(example = "8/8/8/8/8/5k2/8/K1N5 w - - 0 1") @NotBlank @Size(max = 100) @ValidFen String fen,
    @NotNull Difficulty difficulty,
    @NotNull GamePhase gamePhase,
    @NotNull Verdict correctVerdict,
    @NotBlank @Size(max = 2000) String explanation,
    @NotEmpty Set<Long> categoryIds,
    @Schema(description = "One or more accepted reference lines; each move must be legal from the FEN")
    @NotEmpty @Size(max = 10) List<@Valid ReferenceLineRequest> referenceLines,
    @Schema(description = "Optional source and verification data; omitted on update = unchanged")
    @Valid ProvenanceRequest provenance) {
}
