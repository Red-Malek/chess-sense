package com.chesssense.backend.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.regex.Pattern;

/**
 * Structural FEN check: 6 fields, 8 ranks of 8 squares, one king per side, sane pawn and piece
 * counts, valid side to move, castling, en passant and counters. It does not prove that the
 * position is reachable or that a chess evaluation is correct.
 */
public class FenValidator implements ConstraintValidator<ValidFen, String> {

    private static final Pattern CASTLING = Pattern.compile("-|(?=.)K?Q?k?q?");
    private static final Pattern EN_PASSANT = Pattern.compile("-|[a-h][36]");

    @Override
    public boolean isValid(String fen, ConstraintValidatorContext context) {
        // null and blank are reported by @NotBlank, so this stays silent for them
        return fen == null || fen.isBlank() || isValidFen(fen);
    }

    public static boolean isValidFen(String fen) {
        String[] parts = fen.trim().split("\\s+");
        if (parts.length != 6) {
            return false;
        }
        String placement = parts[0];
        String[] ranks = placement.split("/", -1);
        if (ranks.length != 8) {
            return false;
        }
        for (String rank : ranks) {
            int total = 0;
            for (char ch : rank.toCharArray()) {
                if (ch >= '1' && ch <= '8') {
                    total += ch - '0';
                } else if ("pnbrqkPNBRQK".indexOf(ch) >= 0) {
                    total++;
                } else {
                    return false;
                }
            }
            if (total != 8) {
                return false;
            }
        }
        if (count(placement, 'K') != 1 || count(placement, 'k') != 1) {
            return false;
        }
        String edgeRanks = ranks[0] + ranks[7];
        if (edgeRanks.indexOf('P') >= 0 || edgeRanks.indexOf('p') >= 0) {
            return false;
        }
        if (count(placement, 'P') > 8 || count(placement, 'p') > 8) {
            return false;
        }
        long white = "PNBRQK".chars().mapToLong(c -> count(placement, (char) c)).sum();
        long black = "pnbrqk".chars().mapToLong(c -> count(placement, (char) c)).sum();
        if (white > 16 || black > 16) {
            return false;
        }
        if (!parts[1].equals("w") && !parts[1].equals("b")) {
            return false;
        }
        if (!CASTLING.matcher(parts[2]).matches() || !EN_PASSANT.matcher(parts[3]).matches()) {
            return false;
        }
        if (!parts[4].matches("\\d{1,4}") || !parts[5].matches("\\d{1,4}")) {
            return false;
        }
        return Integer.parseInt(parts[5]) >= 1;
    }

    private static long count(String text, char ch) {
        return text.chars().filter(c -> c == ch).count();
    }
}
