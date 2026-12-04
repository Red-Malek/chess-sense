package com.chesssense.backend.dto;

import java.util.List;

/**
 * The signed-in player's progress, computed by the backend from persisted evaluations.
 * Percentages are on a 0-100 scale with one decimal; null means "no data".
 */
public record ProgressResponse(
    Totals totals,
    List<CalibrationBucket> calibration,
    List<Breakdown> byCategory,
    List<Breakdown> byDifficulty,
    List<Breakdown> byGamePhase,
    List<SessionPoint> timeline,
    Thresholds thresholds) {

    /** Calibration verdict for a group of answers. */
    public enum CalibrationLabel { OVERCONFIDENT, UNDERCONFIDENT, WELL_CALIBRATED, INSUFFICIENT_DATA }

    public record Totals(
        int completedSessions,
        int inProgressSessions,
        int evaluatedPositions,
        int correct,
        Double accuracy,
        Double averageConfidence,
        /** averageConfidence - accuracy, in percentage points: > 0 overconfident, < 0 underconfident. */
        Double calibrationGap,
        CalibrationLabel calibrationLabel,
        /** Mean multiclass Brier score, 0 (perfect) to 2 (worst); 0.667 = always 1/3 each. */
        Double brierScore,
        int linesSubmitted,
        int linesAccepted,
        /** Accepted lines / submitted lines; null when no line was submitted. */
        Double lineAcceptanceRate,
        Double averageSecondsSpent) {
    }

    /** Answers whose stated confidence falls into [minConfidence, maxConfidence]. */
    public record CalibrationBucket(
        int minConfidence,
        int maxConfidence,
        int count,
        int correct,
        Double averageConfidence,
        Double accuracy,
        Double gap,
        CalibrationLabel label) {
    }

    /** Results for one category, difficulty or game phase. */
    public record Breakdown(
        String key,
        int count,
        int correct,
        Double accuracy,
        Double averageConfidence,
        Double gap,
        CalibrationLabel label,
        int linesSubmitted,
        int linesAccepted) {
    }

    /** One session in chronological order, for "improvement over time". */
    public record SessionPoint(
        long sessionId,
        String lastAnsweredAt,
        int count,
        Double accuracy,
        Double averageConfidence,
        Double gap,
        /** Accuracy over all answers up to and including this session. */
        Double cumulativeAccuracy) {
    }

    /** The rules used, so the UI can explain them. */
    public record Thresholds(double wellCalibratedWithin, int minimumOverall, int minimumPerGroup) {
    }
}
