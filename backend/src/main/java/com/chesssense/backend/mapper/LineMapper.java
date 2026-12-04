package com.chesssense.backend.mapper;

import com.chesssense.backend.dto.LineMoveResponse;
import com.chesssense.backend.dto.ReferenceLineResponse;
import com.chesssense.backend.entity.Evaluation;
import com.chesssense.backend.entity.Position;
import com.chesssense.backend.entity.PositionReferenceLine;
import com.chesssense.backend.entity.SubmittedLine;
import java.util.Comparator;
import java.util.List;

public final class LineMapper {

    private LineMapper() {
    }

    public static List<ReferenceLineResponse> referenceLines(Position position) {
        return position.getReferenceLines().stream()
            .sorted(Comparator.comparingInt(PositionReferenceLine::getLineIndex))
            .map(LineMapper::referenceLine)
            .toList();
    }

    public static ReferenceLineResponse referenceLine(PositionReferenceLine line) {
        List<LineMoveResponse> moves = line.getMoves().stream()
            .map(m -> new LineMoveResponse(m.getUciMove(), m.getSanMove(), null))
            .toList();
        return new ReferenceLineResponse(line.getLineIndex(), moves, line.getComment());
    }

    /** The player's submitted line (variation 0), or an empty list when none was submitted. */
    public static List<LineMoveResponse> submittedLine(Evaluation evaluation) {
        return evaluation.getLines().stream()
            .min(Comparator.comparingInt(SubmittedLine::getVariationIndex))
            .map(line -> line.getMoves().stream()
                .map(m -> new LineMoveResponse(m.getUciMove(), m.getSanMove(), m.getResultingFen()))
                .toList())
            .orElse(List.of());
    }
}
