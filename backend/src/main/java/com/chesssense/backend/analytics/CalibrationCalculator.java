package com.chesssense.backend.analytics;

import com.chesssense.backend.dto.ProgressResponse;
import com.chesssense.backend.dto.ProgressResponse.Breakdown;
import com.chesssense.backend.dto.ProgressResponse.CalibrationBucket;
import com.chesssense.backend.dto.ProgressResponse.CalibrationLabel;
import com.chesssense.backend.dto.ProgressResponse.SessionPoint;
import com.chesssense.backend.dto.ProgressResponse.Thresholds;
import com.chesssense.backend.dto.ProgressResponse.Totals;
import com.chesssense.backend.entity.LineStatus;
import com.chesssense.backend.entity.Verdict;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * Pure, deterministic progress and calibration statistics. No Spring, no database: the service
 * loads the facts, this class does the arithmetic, and the tests pin the arithmetic down.
 *
 * <p>Scales: confidence is stored as 50-100 (percent) and accuracy is computed in percent, so the
 * calibration gap {@code averageConfidence - accuracy} is in percentage points.
 */
public final class CalibrationCalculator {

    /** |gap| up to this many percentage points counts as well calibrated. */
    public static final double WELL_CALIBRATED_WITHIN = 5.0;
    /** Below this many answers overall, no calibration verdict is given. */
    public static final int MIN_OVERALL = 10;
    /** Below this many answers in a bucket or breakdown group, no verdict is given. */
    public static final int MIN_PER_GROUP = 5;

    /** Confidence buckets: 50-59, 60-69, 70-79, 80-89, 90-100. */
    static final int[][] BUCKETS = {{50, 59}, {60, 69}, {70, 79}, {80, 89}, {90, 100}};

    private CalibrationCalculator() {
    }

    public static ProgressResponse calculate(List<EvaluationFact> facts, int completedSessions, int inProgressSessions) {
        List<EvaluationFact> ordered = facts.stream()
            .sorted(Comparator.comparing(EvaluationFact::submittedAt))
            .toList();
        return new ProgressResponse(
            totals(ordered, completedSessions, inProgressSessions),
            buckets(ordered),
            breakdown(ordered, f -> f.categories()),
            breakdown(ordered, f -> List.of(f.difficulty().name())),
            breakdown(ordered, f -> List.of(f.gamePhase().name())),
            timeline(ordered),
            new Thresholds(WELL_CALIBRATED_WITHIN, MIN_OVERALL, MIN_PER_GROUP));
    }

    // ------------------------------------------------------------------ totals

    static Totals totals(List<EvaluationFact> facts, int completedSessions, int inProgressSessions) {
        Group g = Group.of(facts);
        Double brier = facts.isEmpty() ? null
            : round(facts.stream().mapToDouble(CalibrationCalculator::brier).average().orElse(0), 3);
        Double seconds = facts.stream().filter(f -> f.secondsSpent() != null)
            .mapToInt(EvaluationFact::secondsSpent).average().stream().boxed()
            .map(v -> round(v, 1)).findFirst().orElse(null);
        return new Totals(completedSessions, inProgressSessions, g.count, g.correct,
            g.accuracy(), g.averageConfidence(), g.gap(), g.label(MIN_OVERALL), brier,
            g.linesSubmitted, g.linesAccepted,
            g.linesSubmitted == 0 ? null : round(100.0 * g.linesAccepted / g.linesSubmitted, 1),
            seconds);
    }

    // ------------------------------------------------------------------ calibration buckets

    static List<CalibrationBucket> buckets(List<EvaluationFact> facts) {
        List<CalibrationBucket> result = new ArrayList<>();
        for (int[] range : BUCKETS) {
            Group g = Group.of(facts.stream()
                .filter(f -> f.confidence() >= range[0] && f.confidence() <= range[1]).toList());
            result.add(new CalibrationBucket(range[0], range[1], g.count, g.correct,
                g.averageConfidence(), g.accuracy(), g.gap(), g.label(MIN_PER_GROUP)));
        }
        return result;
    }

    // ------------------------------------------------------------------ breakdowns

    static List<Breakdown> breakdown(List<EvaluationFact> facts, Function<EvaluationFact, List<String>> keys) {
        Map<String, List<EvaluationFact>> byKey = new TreeMap<>();
        for (EvaluationFact f : facts) {
            for (String key : keys.apply(f)) {
                byKey.computeIfAbsent(key, k -> new ArrayList<>()).add(f);
            }
        }
        List<Breakdown> result = new ArrayList<>();
        byKey.forEach((key, group) -> {
            Group g = Group.of(group);
            result.add(new Breakdown(key, g.count, g.correct, g.accuracy(), g.averageConfidence(), g.gap(),
                g.label(MIN_PER_GROUP), g.linesSubmitted, g.linesAccepted));
        });
        return result;
    }

    // ------------------------------------------------------------------ timeline

    static List<SessionPoint> timeline(List<EvaluationFact> ordered) {
        // sessions in order of their first answer
        Map<Long, List<EvaluationFact>> bySession = new LinkedHashMap<>();
        for (EvaluationFact f : ordered) {
            bySession.computeIfAbsent(f.sessionId(), k -> new ArrayList<>()).add(f);
        }
        List<SessionPoint> result = new ArrayList<>();
        int runningCount = 0, runningCorrect = 0;
        for (Map.Entry<Long, List<EvaluationFact>> e : bySession.entrySet()) {
            Group g = Group.of(e.getValue());
            runningCount += g.count;
            runningCorrect += g.correct;
            String last = e.getValue().get(e.getValue().size() - 1).submittedAt().toString();
            result.add(new SessionPoint(e.getKey(), last, g.count, g.accuracy(), g.averageConfidence(), g.gap(),
                round(100.0 * runningCorrect / runningCount, 1)));
        }
        return result;
    }

    // ------------------------------------------------------------------ Brier score

    /**
     * Multiclass Brier score of one answer. The player's answer is read as a probability
     * distribution over the three verdicts: the chosen verdict gets p = confidence / 100 and the
     * two others share the rest equally, (1 - p) / 2 each. The score is the sum over the three
     * verdicts of (probability - outcome)^2, where outcome is 1 for the reference verdict and 0
     * otherwise. Range 0 (certain and right) to 2 (certain and wrong).
     */
    public static double brier(EvaluationFact f) {
        double p = f.confidence() / 100.0;
        double other = (1 - p) / 2;
        double sum = 0;
        for (Verdict v : Verdict.values()) {
            double probability = v == f.userVerdict() ? p : other;
            double outcome = v == f.referenceVerdict() ? 1 : 0;
            sum += (probability - outcome) * (probability - outcome);
        }
        return sum;
    }

    // ------------------------------------------------------------------ helpers

    static double round(double value, int decimals) {
        double factor = Math.pow(10, decimals);
        return Math.round(value * factor) / factor;
    }

    static CalibrationLabel label(Double gap, int count, int minimum) {
        if (gap == null || count < minimum) return CalibrationLabel.INSUFFICIENT_DATA;
        if (gap > WELL_CALIBRATED_WITHIN) return CalibrationLabel.OVERCONFIDENT;
        if (gap < -WELL_CALIBRATED_WITHIN) return CalibrationLabel.UNDERCONFIDENT;
        return CalibrationLabel.WELL_CALIBRATED;
    }

    /** Counts of one group of answers; derived values are rounded only at the end. */
    private record Group(int count, int correct, long confidenceSum, int linesSubmitted, int linesAccepted) {

        static Group of(List<EvaluationFact> facts) {
            int correct = 0, submitted = 0, accepted = 0;
            long confidence = 0;
            for (EvaluationFact f : facts) {
                if (f.correct()) correct++;
                confidence += f.confidence();
                if (f.lineStatus() != LineStatus.NOT_SUBMITTED) submitted++;
                if (f.lineStatus() == LineStatus.ACCEPTED) accepted++;
            }
            return new Group(facts.size(), correct, confidence, submitted, accepted);
        }

        Double accuracy() {
            return count == 0 ? null : round(100.0 * correct / count, 1);
        }

        Double averageConfidence() {
            return count == 0 ? null : round((double) confidenceSum / count, 1);
        }

        /** Computed from unrounded values so rounding never flips a label. */
        Double gap() {
            return count == 0 ? null : round((double) confidenceSum / count - 100.0 * correct / count, 1);
        }

        CalibrationLabel label(int minimum) {
            if (count == 0) return CalibrationLabel.INSUFFICIENT_DATA;
            double raw = (double) confidenceSum / count - 100.0 * correct / count;
            return CalibrationCalculator.label(raw, count, minimum);
        }
    }
}
