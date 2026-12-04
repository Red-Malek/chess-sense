package com.chesssense.backend.chess;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Move generation is verified with perft node counts from the Chess Programming Wiki
 * (https://www.chessprogramming.org/Perft_Results). Depths are kept small so the suite is fast.
 */
class BoardTest {

    private static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
    private static final String KIWIPETE = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1";
    private static final String POSITION_3 = "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1";
    private static final String POSITION_4 = "r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1";
    private static final String POSITION_5 = "rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8";

    private static long perft(Board board, int depth) {
        if (depth == 0) return 1;
        long nodes = 0;
        for (Move m : board.legalMoves()) nodes += perft(board.play(m), depth - 1);
        return nodes;
    }

    @Test
    void perftStartPosition() {
        Board b = Board.fromFen(START);
        assertEquals(20, perft(b, 1));
        assertEquals(400, perft(b, 2));
        assertEquals(8902, perft(b, 3));
    }

    @Test
    void perftKiwipeteCoversCastlingEnPassantAndPromotion() {
        Board b = Board.fromFen(KIWIPETE);
        assertEquals(48, perft(b, 1));
        assertEquals(2039, perft(b, 2));
    }

    @Test
    void perftPosition3CoversEnPassantPins() {
        Board b = Board.fromFen(POSITION_3);
        assertEquals(14, perft(b, 1));
        assertEquals(191, perft(b, 2));
        assertEquals(2812, perft(b, 3));
    }

    @Test
    void perftPositions4And5() {
        assertEquals(6, perft(Board.fromFen(POSITION_4), 1));
        assertEquals(264, perft(Board.fromFen(POSITION_4), 2));
        assertEquals(44, perft(Board.fromFen(POSITION_5), 1));
        assertEquals(1486, perft(Board.fromFen(POSITION_5), 2));
    }

    @Test
    void fenRoundTrip() {
        assertEquals(START, Board.fromFen(START).toFen());
        assertEquals(KIWIPETE, Board.fromFen(KIWIPETE).toFen());
    }

    @Test
    void sanForCommonMoves() {
        Board b = Board.fromFen(START);
        assertEquals("e4", b.san(Move.parseUci("e2e4")));
        assertEquals("Nf3", b.san(Move.parseUci("g1f3")));
    }

    @Test
    void sanForCastlingPromotionAndCaptures() {
        Board kiwi = Board.fromFen(KIWIPETE);
        assertEquals("O-O", kiwi.san(Move.parseUci("e1g1")));
        assertEquals("O-O-O", kiwi.san(Move.parseUci("e1c1")));
        assertEquals("Qxf6", kiwi.san(Move.parseUci("f3f6")));

        Board promo = Board.fromFen(POSITION_4).play(Move.parseUci("f1f2")).play(Move.parseUci("b2a1q"));
        assertEquals("Qxa1", promo.san(Move.parseUci("d1a1")));
        assertEquals("bxa1=Q", Board.fromFen(POSITION_4).play(Move.parseUci("f1f2")).san(Move.parseUci("b2a1q")));
    }

    @Test
    void sanDisambiguatesByFileThenRank() {
        // two white rooks on a1 and h1 can both reach d1
        Board b = Board.fromFen("4k3/8/8/8/8/8/8/R3K2R w - - 0 1").play(Move.parseUci("e1e2"))
            .play(Move.parseUci("e8e7"));
        assertEquals("Rad1", b.san(Move.parseUci("a1d1")));
        assertEquals("Rhd1", b.san(Move.parseUci("h1d1")));
        // two rooks on the same file: a1 and a5 can both reach a3
        Board c = Board.fromFen("4k3/8/8/R7/8/8/8/R3K3 w - - 0 1");
        assertEquals("R1a3", c.san(Move.parseUci("a1a3")));
        assertEquals("R5a3", c.san(Move.parseUci("a5a3")));
    }

    @Test
    void enPassantCaptureAndCheckmateNotation() {
        Board ep = Board.fromFen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 2");
        assertEquals("exd6", ep.san(Move.parseUci("e5d6")));
        assertEquals("4k3/8/3P4/8/8/8/8/4K3 b - - 0 2", ep.play(Move.parseUci("e5d6")).toFen());

        // fool's mate
        Board b = Board.fromFen(START).play(Move.parseUci("f2f3")).play(Move.parseUci("e7e5"))
            .play(Move.parseUci("g2g4"));
        assertEquals("Qh4#", b.san(Move.parseUci("d8h4")));
        assertTrue(b.play(Move.parseUci("d8h4")).isCheckmate());
    }

    @Test
    void illegalMovesAreRejected() {
        Board b = Board.fromFen(START);
        assertEquals(null, b.findLegal(Move.parseUci("e2e5")));
        assertThrows(IllegalArgumentException.class, () -> b.play(Move.parseUci("e1e2")));
        // pinned knight cannot move
        Board pinned = Board.fromFen("4k3/4r3/8/8/8/8/4N3/4K3 w - - 0 1");
        assertEquals(null, pinned.findLegal(Move.parseUci("e2c3")));
    }

    @Test
    void invalidFenIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> Board.fromFen("not a fen"));
        assertThrows(IllegalArgumentException.class, () -> Board.fromFen("8/8/8/8/8/8/8/8 w - - 0 1"));
        // the side that is not to move is in check
        assertThrows(IllegalArgumentException.class,
            () -> Board.fromFen("4k3/8/8/8/8/8/4R3/4K3 w - - 0 1"));
    }

    @Test
    void uciSyntax() {
        assertTrue(Move.isUciSyntax("e2e4"));
        assertTrue(Move.isUciSyntax("E7E8Q"));
        assertFalse(Move.isUciSyntax("e4"));
        assertFalse(Move.isUciSyntax("e2e9"));
        assertEquals("e7e8q", Move.parseUci("E7E8Q").uci());
    }
}
