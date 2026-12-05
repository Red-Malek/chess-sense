import { ProgressBreakdown } from '../../models/progress.model';
import { toRadarAxes } from './radar-axes';

const row = (key: string, count: number, accuracy: number | null, conf: number | null): ProgressBreakdown => ({
  key,
  count,
  correct: 0,
  accuracy,
  averageConfidence: conf,
  gap: null,
  label: 'INSUFFICIENT_DATA',
  linesSubmitted: 0,
  linesAccepted: 0,
});

describe('toRadarAxes', () => {
  it('sorts free-form keys alphabetically', () => {
    const axes = toRadarAxes([row('Tactical', 4, 50, 70), row('Defensive', 2, 100, 80)]);
    expect(axes.map((a) => a.label)).toEqual(['Defensive', 'Tactical']);
  });

  it('keeps a fixed order, translates labels and leaves missing keys empty', () => {
    const axes = toRadarAxes(
      [row('ENDGAME', 6, 66, 75)],
      { OPENING: 'Opening', MIDDLEGAME: 'Middlegame', ENDGAME: 'Endgame' },
      ['OPENING', 'MIDDLEGAME', 'ENDGAME'],
    );
    expect(axes.map((a) => a.label)).toEqual(['Opening', 'Middlegame', 'Endgame']);
    expect(axes[0]).toEqual({ label: 'Opening', accuracy: null, confidence: null, count: 0 });
    expect(axes[2]).toEqual({ label: 'Endgame', accuracy: 66, confidence: 75, count: 6 });
  });
});
