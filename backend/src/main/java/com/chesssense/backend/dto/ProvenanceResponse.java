package com.chesssense.backend.dto;

import com.chesssense.backend.entity.VerificationStatus;

/** Source and verification of a position (administrators only). */
public record ProvenanceResponse(
    String source,
    String sourceUrl,
    String license,
    VerificationStatus verificationStatus,
    String verificationNotes,
    String engineName,
    Integer engineDepth,
    Integer engineEvalCp,
    Integer engineMate,
    String enginePv) {
}
