package com.chesssense.backend.service;

import com.chesssense.backend.chess.LineMatcher;
import com.chesssense.backend.chess.LineValidator;
import com.chesssense.backend.chess.LineValidator.ValidatedMove;
import com.chesssense.backend.dto.ReferenceLineRequest;
import com.chesssense.backend.entity.LineStatus;
import com.chesssense.backend.entity.PositionReferenceLine;
import com.chesssense.backend.entity.PositionReferenceMove;
import com.chesssense.backend.entity.SubmittedLine;
import com.chesssense.backend.entity.SubmittedMove;
import com.chesssense.backend.exception.BadRequestException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Validation, normalization and comparison of calculation lines. Reference lines belong to a
 * position; submitted lines belong to an evaluation. This class never turns one into the other.
 */
@Component
public class CalculationLineService {

    /** Outcome of comparing a submitted line with the reference lines. */
    public record LineMatch(LineStatus status, PositionReferenceLine matchedLine) {
    }

    /**
     * Validates the player's line from the position FEN. Null or empty means "no line".
     *
     * @throws BadRequestException when a move is malformed or illegal
     */
    public List<ValidatedMove> validateSubmittedLine(String fen, List<String> uciMoves) {
        if (uciMoves == null || uciMoves.isEmpty()) {
            return List.of();
        }
        try {
            return LineValidator.validate(fen, uciMoves);
        } catch (LineValidator.IllegalLineException e) {
            throw new BadRequestException("Calculation line rejected: " + e.getMessage());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Stored position FEN is not playable: " + fen, e);
        }
    }

    /** Exact UCI-sequence matching against the accepted reference lines, in index order. */
    public LineMatch match(List<ValidatedMove> submitted, List<PositionReferenceLine> referenceLines) {
        if (submitted.isEmpty()) {
            return new LineMatch(LineStatus.NOT_SUBMITTED, null);
        }
        List<PositionReferenceLine> ordered = referenceLines.stream()
            .sorted(Comparator.comparingInt(PositionReferenceLine::getLineIndex))
            .toList();
        List<String> submittedUci = submitted.stream().map(ValidatedMove::uci).toList();
        OptionalInt hit = LineMatcher.firstExactMatch(submittedUci,
            ordered.stream().map(PositionReferenceLine::uciMoves).toList());
        return hit.isPresent()
            ? new LineMatch(LineStatus.ACCEPTED, ordered.get(hit.getAsInt()))
            : new LineMatch(LineStatus.NOT_ACCEPTED, null);
    }

    /** Entity for the player's line (variation 0). */
    public SubmittedLine toSubmittedLine(List<ValidatedMove> moves) {
        SubmittedLine line = new SubmittedLine();
        line.setVariationIndex(0);
        for (int i = 0; i < moves.size(); i++) {
            ValidatedMove v = moves.get(i);
            SubmittedMove m = new SubmittedMove();
            m.setPlyIndex(i);
            m.setUciMove(v.uci());
            m.setSanMove(v.san());
            m.setResultingFen(v.fenAfter());
            line.addMove(m);
        }
        return line;
    }

    /**
     * Validates and normalizes reference lines for a position FEN.
     *
     * @throws BadRequestException naming the offending line when a move is illegal or two lines are equal
     */
    public List<PositionReferenceLine> buildReferenceLines(String fen, List<ReferenceLineRequest> requests) {
        List<PositionReferenceLine> result = new ArrayList<>();
        Set<List<String>> seen = new HashSet<>();
        for (int i = 0; i < requests.size(); i++) {
            ReferenceLineRequest request = requests.get(i);
            List<ValidatedMove> moves;
            try {
                moves = LineValidator.validate(fen, request.moves());
            } catch (LineValidator.IllegalLineException e) {
                throw new BadRequestException("Reference line " + (i + 1) + ": " + e.getMessage());
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("The FEN is not a playable position: " + e.getMessage());
            }
            if (!seen.add(moves.stream().map(ValidatedMove::uci).toList())) {
                throw new BadRequestException("Reference line " + (i + 1) + " duplicates an earlier line");
            }
            PositionReferenceLine line = new PositionReferenceLine();
            line.setLineIndex(i);
            line.setComment(request.comment() == null || request.comment().isBlank() ? null : request.comment().trim());
            for (int ply = 0; ply < moves.size(); ply++) {
                PositionReferenceMove m = new PositionReferenceMove();
                m.setPlyIndex(ply);
                m.setUciMove(moves.get(ply).uci());
                m.setSanMove(moves.get(ply).san());
                line.addMove(m);
            }
            result.add(line);
        }
        return result;
    }
}
