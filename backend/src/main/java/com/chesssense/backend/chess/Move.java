package com.chesssense.backend.chess;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * One move on the 8x8 board. Squares are 0..63 with a1 = 0, h1 = 7, a8 = 56, h8 = 63.
 * {@code promotion} is 0 for a normal move, otherwise one of 'q', 'r', 'b', 'n'.
 */
public record Move(int from, int to, char promotion) {

    private static final Pattern UCI = Pattern.compile("[a-h][1-8][a-h][1-8][qrbn]?");

    public Move {
        if (from < 0 || from > 63 || to < 0 || to > 63) {
            throw new IllegalArgumentException("square out of range");
        }
    }

    /** The UCI form, e.g. "e2e4" or "e7e8q". Always lower case. */
    public String uci() {
        return Squares.name(from) + Squares.name(to) + (promotion == 0 ? "" : String.valueOf(promotion));
    }

    /** True when the text is syntactically a UCI move (it may still be illegal in a position). */
    public static boolean isUciSyntax(String text) {
        return text != null && UCI.matcher(text.trim().toLowerCase(Locale.ROOT)).matches();
    }

    /** Parses "e2e4" / "e7e8q" (case-insensitive). Throws IllegalArgumentException on bad syntax. */
    public static Move parseUci(String text) {
        if (!isUciSyntax(text)) {
            throw new IllegalArgumentException("not a UCI move: " + text);
        }
        String t = text.trim().toLowerCase(Locale.ROOT);
        char promo = t.length() == 5 ? t.charAt(4) : 0;
        return new Move(Squares.parse(t.substring(0, 2)), Squares.parse(t.substring(2, 4)), promo);
    }

    @Override
    public String toString() {
        return uci();
    }
}
