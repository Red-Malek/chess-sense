package com.chesssense.backend.analytics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.chesssense.backend.dto.ProgressResponse;
import com.chesssense.backend.dto.ProgressResponse.CalibrationBucket;
import com.chesssense.backend.dto.ProgressResponse.CalibrationLabel;
import com.chesssense.backend.entity.Difficulty;
import com.chesssense.backend.entity.GamePhase;
import com.chesssense.backend.entity.LineStatus;
import com.chesssense.backend.entity.Verdict;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CalibrationCalculatorTest {

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");

    private static EvaluationFact fact(long session, int minute, int confidence, boolean correct,
                                       LineStatus line, String... categories) {
        return new EvaluationFact(session, T0.plusSeconds(60L * minute), confidence,
            correct ? Verdict.WHITE_BETTER : Verdict.BLACK_BETTER, Verdict.WHITE_BETTER,
            Difficulty.INTERMEDIATE, GamePhase.MIDDLEGAME, List.of(categories), line, 30);
    }

    private static EvaluationFact fact(int confidence, boolean correct) {
        return fact(1, 0, confidence, correct, LineStatus.NOT_SUBMITTED, "Tactical");
    }

    private static CalibrationBucket bucket(ProgressResponse r, int min) {
        return r.calibration().stream().filter(b -> b.minConfidence() == min).findFirst().orElseThrow();
    }

    @Test
    void emptyHistoryHasNoNumbersButFiveEmptyBuckets() {
        ProgressResponse r = CalibrationCalculator.calculate(List.of(), 0, 0);
        assertEquals(0, r.totals().evaluatedPositions());
        assertNull(r.totals().accuracy());
        assertNull(r.totals().brierScore());
        assertNull(r.totals().lineAcceptanceRate());
        assertEquals(CalibrationLabel.INSUFFICIENT_DATA, r.totals().calibrationLabel());
        assertEquals(5, r.calibration().size());
        assertEquals(0, r.calibration().get(0).count());
    }

    @Test
    void bucketComparesActualAverageConfidenceWithAccuracy() {
        // 20 answers in the 80-89% bucket, 14 correct: accuracy 70%
        List<EvaluationFact> facts = new ArrayList<>();
        for (int i = 0; i < 20; i++) facts.add(fact(i < 10 ? 80 : 86, i < 14));
        ProgressResponse r = CalibrationCalculator.calculate(facts, 1, 0);

        CalibrationBucket b = bucket(r, 80);
        assertEquals(20, b.count());
        assertEquals(14, b.correct());
        assertEquals(83.0, b.averageConfidence(), 1e-9); // (10*80 + 10*86) / 20, not the bucket midpoint
        assertEquals(70.0, b.accuracy(), 1e-9);
        assertEquals(13.0, b.gap(), 1e-9);
        assertEquals(CalibrationLabel.OVERCONFIDENT, b.label());
        assertEquals(0, bucket(r, 50).count());
    }

    @Test
    void bucketBoundariesAreInclusive() {
        ProgressResponse r = CalibrationCalculator.calculate(List.of(fact(59, true), fact(60, true),
            fact(89, true), fact(90, true), fact(100, true)), 0, 1);
        assertEquals(1, bucket(r, 50).count());
        assertEquals(1, bucket(r, 60).count());
        assertEquals(1, bucket(r, 80).count());
        assertEquals(2, bucket(r, 90).count());
    }

    @Test
    void underconfidenceAndGoodCalibrationAreRecognised() {
        List<EvaluationFact> under = new ArrayList<>();
        for (int i = 0; i < 10; i++) under.add(fact(55, i < 9)); // 55% stated, 90% right
        assertEquals(CalibrationLabel.UNDERCONFIDENT, CalibrationCalculator.calculate(under, 1, 0).totals().calibrationLabel());

        List<EvaluationFact> good = new ArrayList<>();
        for (int i = 0; i < 10; i++) good.add(fact(72, i < 7)); // 72% stated, 70% right
        ProgressResponse r = CalibrationCalculator.calculate(good, 1, 0);
        assertEquals(CalibrationLabel.WELL_CALIBRATED, r.totals().calibrationLabel());
        assertEquals(2.0, r.totals().calibrationGap(), 1e-9);
    }

    @Test
    void smallSamplesGetNoVerdict() {
        List<EvaluationFact> few = List.of(fact(95, false), fact(95, false), fact(95, false));
        ProgressResponse r = CalibrationCalculator.calculate(few, 1, 0);
        assertEquals(CalibrationLabel.INSUFFICIENT_DATA, r.totals().calibrationLabel());
        assertEquals(CalibrationLabel.INSUFFICIENT_DATA, bucket(r, 90).label());
        assertEquals(95.0, r.totals().calibrationGap(), 1e-9); // the number is still reported
    }

    @Test
    void brierScoreUsesTheDocumentedThreeClassMapping() {
        // certain and right
        assertEquals(0.0, CalibrationCalculator.brier(fact(100, true)), 1e-12);
        // certain and wrong: chosen class 1 vs 0, reference class 0 vs 1
        assertEquals(2.0, CalibrationCalculator.brier(fact(100, false)), 1e-12);
        // 70% and right: (0.3)^2 + 2 * (0.15)^2 = 0.135
        assertEquals(0.135, CalibrationCalculator.brier(fact(70, true)), 1e-12);
        // 70% and wrong: 0.7^2 + (0.15 - 1)^2 + 0.15^2 = 0.49 + 0.7225 + 0.0225 = 1.235
        assertEquals(1.235, CalibrationCalculator.brier(fact(70, false)), 1e-12);

        ProgressResponse r = CalibrationCalculator.calculate(List.of(fact(70, true), fact(70, false)), 1, 0);
        assertEquals(0.685, r.totals().brierScore(), 1e-9);
    }

    @Test
    void lineAcceptanceIsCountedSeparatelyFromVerdicts() {
        ProgressResponse r = CalibrationCalculator.calculate(List.of(
            fact(1, 0, 70, true, LineStatus.NOT_ACCEPTED, "Tactical"),
            fact(1, 1, 70, false, LineStatus.ACCEPTED, "Tactical"),
            fact(1, 2, 70, true, LineStatus.ACCEPTED, "Tactical"),
            fact(1, 3, 70, true, LineStatus.NOT_SUBMITTED, "Tactical")), 1, 0);
        assertEquals(3, r.totals().linesSubmitted());
        assertEquals(2, r.totals().linesAccepted());
        assertEquals(66.7, r.totals().lineAcceptanceRate(), 1e-9);
        assertEquals(75.0, r.totals().accuracy(), 1e-9);
    }

    @Test
    void positionsWithSeveralCategoriesCountInEachCategory() {
        ProgressResponse r = CalibrationCalculator.calculate(List.of(
            fact(1, 0, 60, true, LineStatus.NOT_SUBMITTED, "Positional", "Tactical"),
            fact(1, 1, 60, false, LineStatus.NOT_SUBMITTED, "Tactical")), 1, 0);
        assertEquals(List.of("Positional", "Tactical"), r.byCategory().stream().map(b -> b.key()).toList());
        assertEquals(1, r.byCategory().get(0).count());
        assertEquals(2, r.byCategory().get(1).count());
        assertEquals(50.0, r.byCategory().get(1).accuracy(), 1e-9);
        assertEquals("INTERMEDIATE", r.byDifficulty().get(0).key());
        assertEquals("MIDDLEGAME", r.byGamePhase().get(0).key());
    }

    @Test
    void timelineFollowsSessionsInOrderWithCumulativeAccuracy() {
        ProgressResponse r = CalibrationCalculator.calculate(List.of(
            fact(2, 10, 80, true, LineStatus.NOT_SUBMITTED, "Tactical"),
            fact(1, 0, 80, false, LineStatus.NOT_SUBMITTED, "Tactical"),
            fact(1, 1, 80, false, LineStatus.NOT_SUBMITTED, "Tactical"),
            fact(2, 11, 80, true, LineStatus.NOT_SUBMITTED, "Tactical")), 2, 0);
        assertEquals(2, r.timeline().size());
        assertEquals(1L, r.timeline().get(0).sessionId());
        assertEquals(0.0, r.timeline().get(0).accuracy(), 1e-9);
        assertEquals(100.0, r.timeline().get(1).accuracy(), 1e-9);
        assertEquals(50.0, r.timeline().get(1).cumulativeAccuracy(), 1e-9);
        assertEquals(30.0, r.totals().averageSecondsSpent(), 1e-9);
    }
}
