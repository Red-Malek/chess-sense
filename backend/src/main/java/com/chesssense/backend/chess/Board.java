package com.chesssense.backend.chess;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A complete, immutable chess position with standard (non-960) rules: legal move generation,
 * castling, en passant, promotion, check detection and SAN output.
 *
 * <p>Pieces use FEN letters: upper case = White, lower case = Black, ' ' = empty square.
 * Self-contained on purpose so the backend can validate calculation lines deterministically
 * without an external chess library. Correctness is guarded by perft tests (BoardTest).
 */
public final class Board {

    private static final int[][] KNIGHT = {{1, 2}, {2, 1}, {2, -1}, {1, -2}, {-1, -2}, {-2, -1}, {-2, 1}, {-1, 2}};
    private static final int[][] KING = {{1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};
    private static final int[][] ROOK_DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[][] BISHOP_DIRS = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
    private static final char[] PROMOTIONS = {'q', 'r', 'b', 'n'};

    private static final int A1 = 0, C1 = 2, D1 = 3, E1 = 4, F1 = 5, G1 = 6, H1 = 7;
    private static final int A8 = 56, C8 = 58, D8 = 59, E8 = 60, F8 = 61, G8 = 62, H8 = 63;

    private final char[] squares;
    private final boolean whiteToMove;
    /** Castling rights: K, Q, k, q. */
    private final boolean wk, wq, bk, bq;
    /** En passant target square or -1. */
    private final int epSquare;
    private final int halfmoveClock;
    private final int fullmoveNumber;

    private Board(char[] squares, boolean whiteToMove, boolean wk, boolean wq, boolean bk, boolean bq,
                  int epSquare, int halfmoveClock, int fullmoveNumber) {
        this.squares = squares;
        this.whiteToMove = whiteToMove;
        this.wk = wk;
        this.wq = wq;
        this.bk = bk;
        this.bq = bq;
        this.epSquare = epSquare;
        this.halfmoveClock = halfmoveClock;
        this.fullmoveNumber = fullmoveNumber;
    }

    // ------------------------------------------------------------------ FEN

    /** Parses a 6-field FEN. Throws IllegalArgumentException when it is malformed. */
    public static Board fromFen(String fen) {
        if (fen == null) {
            throw new IllegalArgumentException("FEN is null");
        }
        String[] parts = fen.trim().split("\\s+");
        if (parts.length != 6) {
            throw new IllegalArgumentException("FEN must have 6 fields");
        }
        char[] sq = new char[64];
        Arrays.fill(sq, ' ');
        String[] ranks = parts[0].split("/", -1);
        if (ranks.length != 8) {
            throw new IllegalArgumentException("FEN placement must have 8 ranks");
        }
        int whiteKings = 0, blackKings = 0;
        for (int i = 0; i < 8; i++) {
            int rank = 7 - i;
            int file = 0;
            for (char ch : ranks[i].toCharArray()) {
                if (ch >= '1' && ch <= '8') {
                    file += ch - '0';
                } else if ("pnbrqkPNBRQK".indexOf(ch) >= 0) {
                    if (file > 7) {
                        throw new IllegalArgumentException("rank too long");
                    }
                    if (ch == 'K') whiteKings++;
                    if (ch == 'k') blackKings++;
                    if ((ch == 'P' || ch == 'p') && (rank == 0 || rank == 7)) {
                        throw new IllegalArgumentException("pawn on first or last rank");
                    }
                    sq[Squares.of(file, rank)] = ch;
                    file++;
                } else {
                    throw new IllegalArgumentException("bad piece character: " + ch);
                }
            }
            if (file != 8) {
                throw new IllegalArgumentException("rank does not have 8 squares");
            }
        }
        if (whiteKings != 1 || blackKings != 1) {
            throw new IllegalArgumentException("each side needs exactly one king");
        }
        boolean white;
        switch (parts[1]) {
            case "w" -> white = true;
            case "b" -> white = false;
            default -> throw new IllegalArgumentException("side to move must be w or b");
        }
        String c = parts[2];
        if (!c.matches("-|K?Q?k?q?") || c.isEmpty()) {
            throw new IllegalArgumentException("bad castling field");
        }
        // Rights that the placement cannot support are dropped, as chess GUIs do.
        boolean wk = c.contains("K") && sq[E1] == 'K' && sq[H1] == 'R';
        boolean wq = c.contains("Q") && sq[E1] == 'K' && sq[A1] == 'R';
        boolean bk = c.contains("k") && sq[E8] == 'k' && sq[H8] == 'r';
        boolean bq = c.contains("q") && sq[E8] == 'k' && sq[A8] == 'r';
        int ep = -1;
        if (!parts[3].equals("-")) {
            if (!parts[3].matches("[a-h][36]")) {
                throw new IllegalArgumentException("bad en passant field");
            }
            ep = Squares.parse(parts[3]);
            // only a square behind a pawn that just moved two steps can be a target
            if (Squares.rank(ep) != (white ? 5 : 2)) {
                ep = -1;
            }
        }
        int half, full;
        try {
            half = Integer.parseInt(parts[4]);
            full = Integer.parseInt(parts[5]);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("bad move counters");
        }
        if (half < 0 || full < 1) {
            throw new IllegalArgumentException("bad move counters");
        }
        Board board = new Board(sq, white, wk, wq, bk, bq, ep, half, full);
        if (board.isAttacked(board.kingSquare(!white), white)) {
            throw new IllegalArgumentException("the side not to move is in check");
        }
        return board;
    }

    /** FEN with the en passant square only when an en passant capture is legal (like python-chess). */
    public String toFen() {
        StringBuilder sb = new StringBuilder();
        for (int rank = 7; rank >= 0; rank--) {
            int empty = 0;
            for (int file = 0; file < 8; file++) {
                char p = squares[Squares.of(file, rank)];
                if (p == ' ') {
                    empty++;
                } else {
                    if (empty > 0) {
                        sb.append(empty);
                        empty = 0;
                    }
                    sb.append(p);
                }
            }
            if (empty > 0) sb.append(empty);
            if (rank > 0) sb.append('/');
        }
        sb.append(whiteToMove ? " w " : " b ");
        String castling = (wk ? "K" : "") + (wq ? "Q" : "") + (bk ? "k" : "") + (bq ? "q" : "");
        sb.append(castling.isEmpty() ? "-" : castling);
        sb.append(' ').append(hasLegalEnPassant() ? Squares.name(epSquare) : "-");
        sb.append(' ').append(halfmoveClock).append(' ').append(fullmoveNumber);
        return sb.toString();
    }

    // ------------------------------------------------------------------ queries

    public boolean whiteToMove() {
        return whiteToMove;
    }

    public char pieceAt(int square) {
        return squares[square];
    }

    public boolean inCheck() {
        return isAttacked(kingSquare(whiteToMove), !whiteToMove);
    }

    public boolean isCheckmate() {
        return inCheck() && legalMoves().isEmpty();
    }

    /** All legal moves for the side to move. */
    public List<Move> legalMoves() {
        List<Move> legal = new ArrayList<>();
        for (Move m : pseudoLegalMoves()) {
            Board after = applyUnchecked(m);
            if (!after.isAttacked(after.kingSquare(whiteToMove), after.whiteToMove)) {
                legal.add(m);
            }
        }
        return legal;
    }

    /** Returns the legal move equal to {@code move}, or null if it is not legal here. */
    public Move findLegal(Move move) {
        for (Move m : legalMoves()) {
            if (m.equals(move)) return m;
        }
        return null;
    }

    /** Plays a legal move. Throws IllegalArgumentException if the move is not legal. */
    public Board play(Move move) {
        if (findLegal(move) == null) {
            throw new IllegalArgumentException("illegal move: " + move.uci());
        }
        return applyUnchecked(move);
    }

    /** Standard algebraic notation of a legal move in this position, with + or #. */
    public String san(Move move) {
        if (findLegal(move) == null) {
            throw new IllegalArgumentException("illegal move: " + move.uci());
        }
        char piece = squares[move.from()];
        char type = Character.toLowerCase(piece);
        StringBuilder sb = new StringBuilder();
        if (type == 'k' && Math.abs(Squares.file(move.to()) - Squares.file(move.from())) == 2) {
            sb.append(Squares.file(move.to()) > Squares.file(move.from()) ? "O-O" : "O-O-O");
        } else {
            boolean capture = squares[move.to()] != ' '
                || (type == 'p' && Squares.file(move.from()) != Squares.file(move.to()));
            if (type == 'p') {
                if (capture) sb.append((char) ('a' + Squares.file(move.from()))).append('x');
                sb.append(Squares.name(move.to()));
                if (move.promotion() != 0) sb.append('=').append(Character.toUpperCase(move.promotion()));
            } else {
                sb.append(Character.toUpperCase(type));
                sb.append(disambiguation(move, piece));
                if (capture) sb.append('x');
                sb.append(Squares.name(move.to()));
            }
        }
        Board after = applyUnchecked(move);
        if (after.inCheck()) {
            sb.append(after.legalMoves().isEmpty() ? '#' : '+');
        }
        return sb.toString();
    }

    private String disambiguation(Move move, char piece) {
        boolean ambiguous = false, sameFile = false, sameRank = false;
        for (Move other : legalMoves()) {
            if (other.to() != move.to() || other.from() == move.from() || squares[other.from()] != piece) {
                continue;
            }
            ambiguous = true;
            if (Squares.file(other.from()) == Squares.file(move.from())) sameFile = true;
            if (Squares.rank(other.from()) == Squares.rank(move.from())) sameRank = true;
        }
        if (!ambiguous) return "";
        String from = Squares.name(move.from());
        if (!sameFile) return from.substring(0, 1);
        if (!sameRank) return from.substring(1, 2);
        return from;
    }

    // ------------------------------------------------------------------ move generation

    private List<Move> pseudoLegalMoves() {
        List<Move> moves = new ArrayList<>(48);
        for (int from = 0; from < 64; from++) {
            char p = squares[from];
            if (p == ' ' || isWhite(p) != whiteToMove) continue;
            switch (Character.toLowerCase(p)) {
                case 'p' -> pawnMoves(from, moves);
                case 'n' -> stepMoves(from, KNIGHT, moves);
                case 'b' -> slideMoves(from, BISHOP_DIRS, moves);
                case 'r' -> slideMoves(from, ROOK_DIRS, moves);
                case 'q' -> {
                    slideMoves(from, ROOK_DIRS, moves);
                    slideMoves(from, BISHOP_DIRS, moves);
                }
                case 'k' -> {
                    stepMoves(from, KING, moves);
                    castlingMoves(from, moves);
                }
                default -> throw new IllegalStateException("unknown piece " + p);
            }
        }
        return moves;
    }

    private void pawnMoves(int from, List<Move> moves) {
        int dir = whiteToMove ? 1 : -1;
        int f = Squares.file(from), r = Squares.rank(from);
        int startRank = whiteToMove ? 1 : 6;
        int lastRank = whiteToMove ? 7 : 0;
        int r1 = r + dir;
        if (!Squares.onBoard(f, r1)) return;
        int one = Squares.of(f, r1);
        if (squares[one] == ' ') {
            addPawnMove(from, one, r1 == lastRank, moves);
            if (r == startRank) {
                int two = Squares.of(f, r + 2 * dir);
                if (squares[two] == ' ') moves.add(new Move(from, two, (char) 0));
            }
        }
        for (int df = -1; df <= 1; df += 2) {
            int cf = f + df;
            if (!Squares.onBoard(cf, r1)) continue;
            int to = Squares.of(cf, r1);
            char target = squares[to];
            if ((target != ' ' && isWhite(target) != whiteToMove) || to == epSquare) {
                addPawnMove(from, to, r1 == lastRank, moves);
            }
        }
    }

    private static void addPawnMove(int from, int to, boolean promotes, List<Move> moves) {
        if (promotes) {
            for (char promo : PROMOTIONS) moves.add(new Move(from, to, promo));
        } else {
            moves.add(new Move(from, to, (char) 0));
        }
    }

    private void stepMoves(int from, int[][] offsets, List<Move> moves) {
        int f = Squares.file(from), r = Squares.rank(from);
        for (int[] o : offsets) {
            int nf = f + o[0], nr = r + o[1];
            if (!Squares.onBoard(nf, nr)) continue;
            int to = Squares.of(nf, nr);
            char target = squares[to];
            if (target == ' ' || isWhite(target) != whiteToMove) moves.add(new Move(from, to, (char) 0));
        }
    }

    private void slideMoves(int from, int[][] dirs, List<Move> moves) {
        int f = Squares.file(from), r = Squares.rank(from);
        for (int[] d : dirs) {
            int nf = f + d[0], nr = r + d[1];
            while (Squares.onBoard(nf, nr)) {
                int to = Squares.of(nf, nr);
                char target = squares[to];
                if (target == ' ') {
                    moves.add(new Move(from, to, (char) 0));
                } else {
                    if (isWhite(target) != whiteToMove) moves.add(new Move(from, to, (char) 0));
                    break;
                }
                nf += d[0];
                nr += d[1];
            }
        }
    }

    private void castlingMoves(int from, List<Move> moves) {
        boolean enemy = !whiteToMove;
        if (whiteToMove && from == E1) {
            if (wk && squares[F1] == ' ' && squares[G1] == ' ' && squares[H1] == 'R'
                && !isAttacked(E1, enemy) && !isAttacked(F1, enemy) && !isAttacked(G1, enemy)) {
                moves.add(new Move(E1, G1, (char) 0));
            }
            if (wq && squares[D1] == ' ' && squares[C1] == ' ' && squares[1] == ' ' && squares[A1] == 'R'
                && !isAttacked(E1, enemy) && !isAttacked(D1, enemy) && !isAttacked(C1, enemy)) {
                moves.add(new Move(E1, C1, (char) 0));
            }
        } else if (!whiteToMove && from == E8) {
            if (bk && squares[F8] == ' ' && squares[G8] == ' ' && squares[H8] == 'r'
                && !isAttacked(E8, enemy) && !isAttacked(F8, enemy) && !isAttacked(G8, enemy)) {
                moves.add(new Move(E8, G8, (char) 0));
            }
            if (bq && squares[D8] == ' ' && squares[C8] == ' ' && squares[57] == ' ' && squares[A8] == 'r'
                && !isAttacked(E8, enemy) && !isAttacked(D8, enemy) && !isAttacked(C8, enemy)) {
                moves.add(new Move(E8, C8, (char) 0));
            }
        }
    }

    /** Applies a pseudo-legal move without checking legality. */
    private Board applyUnchecked(Move m) {
        char[] sq = squares.clone();
        char piece = sq[m.from()];
        char type = Character.toLowerCase(piece);
        boolean capture = sq[m.to()] != ' ';
        sq[m.to()] = piece;
        sq[m.from()] = ' ';

        if (type == 'p') {
            if (m.to() == epSquare && Squares.file(m.from()) != Squares.file(m.to()) && !capture) {
                // en passant: the captured pawn stands behind the target square
                sq[Squares.of(Squares.file(m.to()), Squares.rank(m.from()))] = ' ';
                capture = true;
            }
            if (m.promotion() != 0) {
                sq[m.to()] = whiteToMove ? Character.toUpperCase(m.promotion()) : m.promotion();
            }
        }
        if (type == 'k' && Math.abs(Squares.file(m.to()) - Squares.file(m.from())) == 2) {
            int rank = Squares.rank(m.from());
            boolean kingSide = Squares.file(m.to()) == 6;
            int rookFrom = Squares.of(kingSide ? 7 : 0, rank);
            int rookTo = Squares.of(kingSide ? 5 : 3, rank);
            sq[rookTo] = sq[rookFrom];
            sq[rookFrom] = ' ';
        }

        boolean nwk = wk, nwq = wq, nbk = bk, nbq = bq;
        if (piece == 'K') { nwk = false; nwq = false; }
        if (piece == 'k') { nbk = false; nbq = false; }
        if (m.from() == H1 || m.to() == H1) nwk = false;
        if (m.from() == A1 || m.to() == A1) nwq = false;
        if (m.from() == H8 || m.to() == H8) nbk = false;
        if (m.from() == A8 || m.to() == A8) nbq = false;

        int ep = -1;
        if (type == 'p' && Math.abs(Squares.rank(m.to()) - Squares.rank(m.from())) == 2) {
            ep = Squares.of(Squares.file(m.from()), (Squares.rank(m.from()) + Squares.rank(m.to())) / 2);
        }
        int half = (type == 'p' || capture) ? 0 : halfmoveClock + 1;
        int full = whiteToMove ? fullmoveNumber : fullmoveNumber + 1;
        return new Board(sq, !whiteToMove, nwk, nwq, nbk, nbq, ep, half, full);
    }

    private boolean hasLegalEnPassant() {
        if (epSquare < 0) return false;
        for (Move m : legalMoves()) {
            if (m.to() == epSquare && Character.toLowerCase(squares[m.from()]) == 'p'
                && Squares.file(m.from()) != Squares.file(m.to())) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ attacks

    private int kingSquare(boolean white) {
        char king = white ? 'K' : 'k';
        for (int i = 0; i < 64; i++) {
            if (squares[i] == king) return i;
        }
        throw new IllegalStateException("no king");
    }

    /** True when {@code square} is attacked by a piece of the given colour. */
    boolean isAttacked(int square, boolean byWhite) {
        int f = Squares.file(square), r = Squares.rank(square);
        // pawns: a white pawn attacks upwards, so it stands one rank below
        int pr = byWhite ? r - 1 : r + 1;
        char pawn = byWhite ? 'P' : 'p';
        for (int df = -1; df <= 1; df += 2) {
            if (Squares.onBoard(f + df, pr) && squares[Squares.of(f + df, pr)] == pawn) return true;
        }
        if (attackedByStep(f, r, KNIGHT, byWhite ? 'N' : 'n')) return true;
        if (attackedByStep(f, r, KING, byWhite ? 'K' : 'k')) return true;
        char queen = byWhite ? 'Q' : 'q';
        if (attackedBySlide(f, r, ROOK_DIRS, byWhite ? 'R' : 'r', queen)) return true;
        return attackedBySlide(f, r, BISHOP_DIRS, byWhite ? 'B' : 'b', queen);
    }

    private boolean attackedByStep(int f, int r, int[][] offsets, char attacker) {
        for (int[] o : offsets) {
            int nf = f + o[0], nr = r + o[1];
            if (Squares.onBoard(nf, nr) && squares[Squares.of(nf, nr)] == attacker) return true;
        }
        return false;
    }

    private boolean attackedBySlide(int f, int r, int[][] dirs, char slider, char queen) {
        for (int[] d : dirs) {
            int nf = f + d[0], nr = r + d[1];
            while (Squares.onBoard(nf, nr)) {
                char p = squares[Squares.of(nf, nr)];
                if (p != ' ') {
                    if (p == slider || p == queen) return true;
                    break;
                }
                nf += d[0];
                nr += d[1];
            }
        }
        return false;
    }

    private static boolean isWhite(char piece) {
        return Character.isUpperCase(piece);
    }
}
