package com.chesssense.backend.dto;

import com.chesssense.backend.entity.VerificationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

@Schema(description = "Source and verification of a position. Omitted: source 'manual', UNVERIFIED.")
public record ProvenanceRequest(
    @Schema(example = "Classical rook-endgame theory: Lucena position") @Size(max = 255) String source,
    @Size(max = 500) String sourceUrl,
    @Schema(example = "Original compilation (no third-party data)") @Size(max = 255) String license,
    VerificationStatus verificationStatus,
    @Size(max = 2000) String verificationNotes,
    @Schema(example = "Stockfish 19 WASM") @Size(max = 100) String engineName,
    @Min(1) Integer engineDepth,
    @Schema(description = "Centipawns, White's point of view") Integer engineEvalCp,
    @Schema(description = "Mate in N, White's point of view") Integer engineMate,
    @Size(max = 2000) String enginePv) {
}
