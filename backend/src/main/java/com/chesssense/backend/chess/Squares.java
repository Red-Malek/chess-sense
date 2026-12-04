package com.chesssense.backend.chess;

/** Square index helpers. a1 = 0, b1 = 1, ..., h8 = 63. */
public final class Squares {

    private Squares() {
    }

    public static int file(int square) {
        return square & 7;
    }

    public static int rank(int square) {
        return square >> 3;
    }

    public static int of(int file, int rank) {
        return rank * 8 + file;
    }

    public static boolean onBoard(int file, int rank) {
        return file >= 0 && file < 8 && rank >= 0 && rank < 8;
    }

    public static String name(int square) {
        return "" + (char) ('a' + file(square)) + (char) ('1' + rank(square));
    }

    public static int parse(String name) {
        if (name == null || name.length() != 2) {
            throw new IllegalArgumentException("bad square: " + name);
        }
        int f = name.charAt(0) - 'a';
        int r = name.charAt(1) - '1';
        if (!onBoard(f, r)) {
            throw new IllegalArgumentException("bad square: " + name);
        }
        return of(f, r);
    }
}
