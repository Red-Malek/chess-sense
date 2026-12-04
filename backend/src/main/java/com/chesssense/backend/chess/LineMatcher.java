package com.chesssense.backend.chess;

import java.util.List;
import java.util.OptionalInt;

/**
 * Deterministic comparison of a submitted line with a position's accepted reference lines.
 *
 * <p>Rule (initial version): the submitted line is accepted when its normalized UCI move
 * sequence is exactly equal to one accepted reference line - same moves, same order, same
 * length. No transpositions, no prefixes, no partial credit. Reference lines are checked in
 * the given order, so the result is the index of the first equal line.
 */
public final class LineMatcher {

    private LineMatcher() {
    }

    /**
     * @param submitted  normalized UCI moves of the player's line (must not be empty)
     * @param references normalized UCI moves of each accepted reference line, in reference order
     * @return index into {@code references} of the first exactly equal line, or empty
     */
    public static OptionalInt firstExactMatch(List<String> submitted, List<List<String>> references) {
        if (submitted == null || submitted.isEmpty()) {
            return OptionalInt.empty();
        }
        for (int i = 0; i < references.size(); i++) {
            List<String> reference = references.get(i);
            if (reference != null && !reference.isEmpty() && reference.equals(submitted)) {
                return OptionalInt.of(i);
            }
        }
        return OptionalInt.empty();
    }
}
