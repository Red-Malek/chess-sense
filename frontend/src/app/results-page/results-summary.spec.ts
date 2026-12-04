import { EvaluationResult } from '../models/session.model';
import { summarize } from './results-summary';

const result = (correct: boolean, confidence: number): EvaluationResult => ({
  id: 1,
  sessionPositionId: 1,
  orderIndex: 0,
  positionId: 1,
  userVerdict: 'EQUAL',
  confidence,
  secondsSpent: null,
  submittedAt: '2026-01-01T10:00:00Z',
  correctVerdict: correct ? 'EQUAL' : 'WHITE_BETTER',
  correct,
  explanation: '',
  sessionCompleted: false,
  lineStatus: 'NOT_SUBMITTED',
  submittedLine: [],
  matchedReferenceLineIndex: null,
  referenceLines: [],
  referenceReviewSuggested: false,
});

describe('summarize', () => {
  it('has no calibration when nothing was answered', () => {
    const s = summarize([], 5);
    expect(s.answered).toBe(0);
    expect(s.total).toBe(5);
    expect(s.calibration).toBeNull();
  });

  it('computes accuracy and average confidence', () => {
    const s = summarize([result(true, 80), result(false, 60)], 2);
    expect(s.correct).toBe(1);
    expect(s.accuracy).toBe(50);
    expect(s.averageConfidence).toBe(70);
    expect(s.gap).toBe(20);
  });

  it('flags overconfidence', () => {
    expect(summarize([result(false, 90), result(false, 90)], 2).calibration).toBe('overconfident');
  });

  it('flags underconfidence', () => {
    expect(summarize([result(true, 50), result(true, 50)], 2).calibration).toBe('underconfident');
  });

  it('treats a gap within 5 points as well calibrated', () => {
    expect(summarize([result(true, 75), result(true, 75), result(true, 75), result(false, 75)], 4).calibration).toBe('well-calibrated');
  });
});
