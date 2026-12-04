import { EvaluationResult } from '../models/session.model';

export type Calibration = 'overconfident' | 'underconfident' | 'well-calibrated';

export interface ResultsSummary {
  answered: number;
  total: number;
  correct: number;
  /** Percentage of answered positions judged correctly, rounded. */
  accuracy: number;
  /** Mean confidence over answered positions, rounded. */
  averageConfidence: number;
  /** averageConfidence minus accuracy, in percentage points. */
  gap: number;
  /** Null when nothing has been answered. Within 5 points counts as well calibrated. */
  calibration: Calibration | null;
  /** Answers that came with a calculation line. */
  linesSubmitted: number;
  /** Submitted lines that matched an accepted reference line. Independent of `correct`. */
  linesAccepted: number;
}

const TOLERANCE = 5;

export function summarize(results: readonly EvaluationResult[], total: number): ResultsSummary {
  const answered = results.length;
  if (answered === 0) {
    return {
      answered,
      total,
      correct: 0,
      accuracy: 0,
      averageConfidence: 0,
      gap: 0,
      calibration: null,
      linesSubmitted: 0,
      linesAccepted: 0,
    };
  }
  const correct = results.filter((r) => r.correct).length;
  const accuracy = Math.round((correct / answered) * 100);
  const averageConfidence = Math.round(results.reduce((sum, r) => sum + r.confidence, 0) / answered);
  const gap = averageConfidence - accuracy;
  const calibration: Calibration =
    gap > TOLERANCE ? 'overconfident' : gap < -TOLERANCE ? 'underconfident' : 'well-calibrated';
  const linesSubmitted = results.filter((r) => r.lineStatus !== 'NOT_SUBMITTED').length;
  const linesAccepted = results.filter((r) => r.lineStatus === 'ACCEPTED').length;
  return {
    answered,
    total,
    correct,
    accuracy,
    averageConfidence,
    gap,
    calibration,
    linesSubmitted,
    linesAccepted,
  };
}
