package com.chesssense.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

@Schema(description = "A batch of curated positions, e.g. produced by tools/dataset/build_dataset.py")
public record PositionImportRequest(@NotEmpty @Size(max = 500) List<@Valid PositionImportItem> positions) {
}
