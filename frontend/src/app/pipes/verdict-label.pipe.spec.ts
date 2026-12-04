import { VerdictLabelPipe } from './verdict-label.pipe';

describe('VerdictLabelPipe', () => {
  const pipe = new VerdictLabelPipe();

  it('labels every verdict', () => {
    expect(pipe.transform('WHITE_BETTER')).toBe('White is better');
    expect(pipe.transform('EQUAL')).toBe('Equal');
    expect(pipe.transform('BLACK_BETTER')).toBe('Black is better');
  });

  it('returns an empty string when there is no verdict', () => {
    expect(pipe.transform(null)).toBe('');
    expect(pipe.transform(undefined)).toBe('');
  });
});
