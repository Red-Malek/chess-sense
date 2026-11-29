package com.chesssense.backend;

import static org.assertj.core.api.Assertions.assertThat;

import com.chesssense.backend.validation.FenValidator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FenValidatorTest {

    @ParameterizedTest
    @ValueSource(strings = {
        "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
        "8/8/8/8/8/5k2/8/K1N5 w - - 0 1",
        "rnbqkbnr/pppp1ppp/8/4p3/6P1/5P2/PPPPP2P/RNBQKBNR b KQkq g3 0 2"
    })
    void acceptsValidFen(String fen) {
        assertThat(FenValidator.isValidFen(fen)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "not a fen",
        "8/8/8/8/8/8/8 w - - 0 1",                                          // 7 ranks
        "8/8/8/8/8/8/8/8 w - - 0 1",                                        // no kings
        "K7/8/8/8/8/8/8/K6k w - - 0 1",                                     // two white kings
        "8/8/8/8/8/8/8/K6X w - - 0 1",                                      // bad piece letter
        "8/8/8/8/8/8/8/K5k w - - 0 1",                                      // rank has 7 squares
        "P7/8/8/8/8/8/8/K6k w - - 0 1",                                     // pawn on 8th rank
        "8/8/8/8/8/8/8/K6k x - - 0 1",                                      // bad side to move
        "8/8/8/8/8/8/8/K6k w KQkqx - 0 1",                                  // bad castling field
        "8/8/8/8/8/8/8/K6k w - e5 0 1",                                     // bad en passant square
        "8/8/8/8/8/8/8/K6k w - - 0 0"                                       // fullmove must be >= 1
    })
    void rejectsInvalidFen(String fen) {
        assertThat(FenValidator.isValidFen(fen)).isFalse();
    }
}
