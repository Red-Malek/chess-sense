package com.chesssense.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Result of an import. Existing positions (same FEN) are skipped, never overwritten.")
public record PositionImportReport(int created, int skipped, List<String> skippedFens) {
}
