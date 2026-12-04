package com.chesssense.backend.mapper;

import com.chesssense.backend.dto.CategoryResponse;
import com.chesssense.backend.dto.PositionAdminResponse;
import com.chesssense.backend.dto.PositionPlayResponse;
import com.chesssense.backend.dto.ProvenanceResponse;
import com.chesssense.backend.entity.Category;
import com.chesssense.backend.entity.Position;
import java.util.Comparator;
import java.util.List;

public final class PositionMapper {

    private PositionMapper() {
    }

    public static PositionPlayResponse toPlay(Position p) {
        return new PositionPlayResponse(
            p.getId(), p.getFen(), p.getDifficulty(), p.getGamePhase(), categories(p));
    }

    public static PositionAdminResponse toAdmin(Position p) {
        return new PositionAdminResponse(
            p.getId(), p.getFen(), p.getDifficulty(), p.getGamePhase(),
            p.getCorrectVerdict(), p.getExplanation(), categories(p), LineMapper.referenceLines(p),
            provenance(p));
    }

    public static ProvenanceResponse provenance(Position p) {
        return new ProvenanceResponse(p.getSource(), p.getSourceUrl(), p.getLicense(), p.getVerificationStatus(),
            p.getVerificationNotes(), p.getEngineName(), p.getEngineDepth(), p.getEngineEvalCp(),
            p.getEngineMate(), p.getEnginePv());
    }

    private static List<CategoryResponse> categories(Position p) {
        return p.getCategories().stream()
            .sorted(Comparator.comparing(Category::getName))
            .map(CategoryMapper::toResponse)
            .toList();
    }
}
