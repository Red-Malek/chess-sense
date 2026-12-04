/** Mirrors ProgressResponse of GET /api/progress. Percentages are 0-100; null means no data. */
export type CalibrationLabel = 'OVERCONFIDENT' | 'UNDERCONFIDENT' | 'WELL_CALIBRATED' | 'INSUFFICIENT_DATA';

export interface ProgressTotals {
  completedSessions: number;
  inProgressSessions: number;
  evaluatedPositions: number;
  correct: number;
  accuracy: number | null;
  averageConfidence: number | null;
  /** averageConfidence - accuracy, in percentage points. */
  calibrationGap: number | null;
  calibrationLabel: CalibrationLabel;
  brierScore: number | null;
  linesSubmitted: number;
  linesAccepted: number;
  lineAcceptanceRate: number | null;
  averageSecondsSpent: number | null;
}

export interface CalibrationBucket {
  minConfidence: number;
  maxConfidence: number;
  count: number;
  correct: number;
  averageConfidence: number | null;
  accuracy: number | null;
  gap: number | null;
  label: CalibrationLabel;
}

export interface ProgressBreakdown {
  key: string;
  count: number;
  correct: number;
  accuracy: number | null;
  averageConfidence: number | null;
  gap: number | null;
  label: CalibrationLabel;
  linesSubmitted: number;
  linesAccepted: number;
}

export interface SessionPoint {
  sessionId: number;
  lastAnsweredAt: string;
  count: number;
  accuracy: number | null;
  averageConfidence: number | null;
  gap: number | null;
  cumulativeAccuracy: number | null;
}

export interface Progress {
  totals: ProgressTotals;
  calibration: CalibrationBucket[];
  byCategory: ProgressBreakdown[];
  byDifficulty: ProgressBreakdown[];
  byGamePhase: ProgressBreakdown[];
  timeline: SessionPoint[];
  thresholds: { wellCalibratedWithin: number; minimumOverall: number; minimumPerGroup: number };
}
