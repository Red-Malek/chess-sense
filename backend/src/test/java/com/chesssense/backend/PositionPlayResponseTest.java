package com.chesssense.backend;

import static org.assertj.core.api.Assertions.assertThat;

import com.chesssense.backend.dto.PositionPlayResponse;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Guards the rule that players never receive reference answers before submitting. */
class PositionPlayResponseTest {

    @Test
    void playDtoHasNoReferenceFields() {
        List<String> names = Arrays.stream(PositionPlayResponse.class.getRecordComponents())
            .map(RecordComponent::getName)
            .toList();
        assertThat(names).doesNotContain("correctVerdict", "verdict", "explanation", "referenceLines");
        assertThat(names).containsExactlyInAnyOrder("id", "fen", "difficulty", "gamePhase", "categories");
    }
}
