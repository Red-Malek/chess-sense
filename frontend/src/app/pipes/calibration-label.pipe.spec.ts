import { CalibrationLabelPipe } from './calibration-label.pipe';

describe('CalibrationLabelPipe', () => {
  const pipe = new CalibrationLabelPipe();

  it('labels every calibration verdict', () => {
    expect(pipe.transform('OVERCONFIDENT')).toBe('Overconfident');
    expect(pipe.transform('UNDERCONFIDENT')).toBe('Underconfident');
    expect(pipe.transform('WELL_CALIBRATED')).toBe('Well calibrated');
    expect(pipe.transform('INSUFFICIENT_DATA')).toBe('Not enough data');
    expect(pipe.transform(null)).toBe('');
  });
});
