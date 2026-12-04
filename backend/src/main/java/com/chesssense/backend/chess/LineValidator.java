package com.chesssense.backend.chess;

import java.util.ArrayList;
import java.util.List;

/**
 * Replays a sequence of UCI moves from a start FEN and checks that every move is legal.
 * The result is the normalized line: lower-case UCI, SAN and the FEN after each move.
 */
public final class LineValidator {

    private LineValidator() {
    }

    /** One validated ply. */
    public record ValidatedMove(String uci, String san, String fenAfter) {
    }

    /** Thrown when a move is malformed or illegal. {@code plyIndex} is 0-based. */
    public static final class IllegalLineException extends RuntimeException {
        private final int plyIndex;

        public IllegalLineException(int plyIndex, String message) {
            super(message);
            this.plyIndex = plyIndex;
        }

        public int plyIndex() {
            return plyIndex;
        }
    }

    /**
     * Validates {@code uciMoves} from {@code startFen}.
     *
     * @throws IllegalArgumentException if the start FEN itself is invalid
     * @throws IllegalLineException     if a move is malformed or not legal at its turn
     */
    public static List<ValidatedMove> validate(String startFen, List<String> uciMoves) {
        Board board = Board.fromFen(startFen);
        List<ValidatedMove> result = new ArrayList<>(uciMoves.size());
        for (int i = 0; i < uciMoves.size(); i++) {
            String raw = uciMoves.get(i);
            if (!Move.isUciSyntax(raw)) {
                throw new IllegalLineException(i, "Move " + (i + 1) + " ('" + raw + "') is not in UCI format");
            }
            Move move = board.findLegal(Move.parseUci(raw));
            if (move == null) {
                throw new IllegalLineException(i, "Move " + (i + 1) + " (" + Move.parseUci(raw).uci()
                    + ") is not legal in this position");
            }
            String san = board.san(move);
            board = board.play(move);
            result.add(new ValidatedMove(move.uci(), san, board.toFen()));
        }
        return result;
    }

    /** Lower-cased, trimmed UCI strings, in order. */
    public static List<String> normalize(List<String> uciMoves) {
        return uciMoves.stream().map(m -> Move.parseUci(m).uci()).toList();
    }
}
