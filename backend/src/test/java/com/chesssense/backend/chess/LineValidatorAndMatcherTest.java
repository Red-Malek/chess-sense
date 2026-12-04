package com.chesssense.backend.chess;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class LineValidatorAndMatcherTest {

    private static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    private static final List<List<String>> REFERENCES = List.of(
        List.of("e2e4", "e7e5", "g1f3"),
        List.of("d2d4", "d7d5", "c2c4"),
        List.of("c2c4"));

    // ---------------------------------------------------------------- validation

    @Test
    void validLineIsNormalizedWithSanAndFen() {
        List<LineValidator.ValidatedMove> line = LineValidator.validate(START, List.of("E2E4", " e7e5 ", "g1f3"));
        assertEquals(3, line.size());
        assertEquals("e2e4", line.get(0).uci());
        assertEquals("e4", line.get(0).san());
        assertEquals("Nf3", line.get(2).san());
        assertEquals("rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq - 1 2", line.get(2).fenAfter());
    }

    @Test
    void illegalMoveSequenceIsRejectedWithItsPly() {
        LineValidator.IllegalLineException ex = assertThrows(LineValidator.IllegalLineException.class,
            () -> LineValidator.validate(START, List.of("e2e4", "e7e5", "e4e5")));
        assertEquals(2, ex.plyIndex());
        assertTrue(ex.getMessage().contains("Move 3"));
    }

    @Test
    void malformedMoveIsRejected() {
        LineValidator.IllegalLineException ex = assertThrows(LineValidator.IllegalLineException.class,
            () -> LineValidator.validate(START, List.of("Nf3")));
        assertEquals(0, ex.plyIndex());
    }

    @Test
    void promotionMustNameThePiece() {
        String fen = "8/4P3/8/8/8/8/k7/4K3 w - - 0 1";
        assertThrows(LineValidator.IllegalLineException.class, () -> LineValidator.validate(fen, List.of("e7e8")));
        assertEquals("e8=Q", LineValidator.validate(fen, List.of("e7e8q")).get(0).san());
        assertEquals("e8=N", LineValidator.validate(fen, List.of("e7e8n")).get(0).san());
    }

    // ---------------------------------------------------------------- matching

    @Test
    void lineMatchingTheFirstReferenceIsAccepted() {
        assertEquals(OptionalInt.of(0),
            LineMatcher.firstExactMatch(List.of("e2e4", "e7e5", "g1f3"), REFERENCES));
    }

    @Test
    void lineMatchingAnotherReferenceIsAccepted() {
        assertEquals(OptionalInt.of(1),
            LineMatcher.firstExactMatch(List.of("d2d4", "d7d5", "c2c4"), REFERENCES));
        assertEquals(OptionalInt.of(2), LineMatcher.firstExactMatch(List.of("c2c4"), REFERENCES));
    }

    @Test
    void legalLineMatchingNoReferenceIsNotAccepted() {
        // legal, but a different move order / length / prefix: exact matching rejects all three
        assertFalse(LineMatcher.firstExactMatch(List.of("g1f3", "e7e5", "e2e4"), REFERENCES).isPresent());
        assertFalse(LineMatcher.firstExactMatch(List.of("e2e4", "e7e5"), REFERENCES).isPresent());
        assertFalse(LineMatcher.firstExactMatch(List.of("e2e4", "e7e5", "g1f3", "b8c6"), REFERENCES).isPresent());
    }

    @Test
    void missingLineIsNeverAccepted() {
        assertFalse(LineMatcher.firstExactMatch(List.of(), REFERENCES).isPresent());
        assertFalse(LineMatcher.firstExactMatch(null, REFERENCES).isPresent());
    }

    @Test
    void positionWithoutReferenceLinesAcceptsNothing() {
        assertFalse(LineMatcher.firstExactMatch(List.of("e2e4"), List.of()).isPresent());
    }
}
