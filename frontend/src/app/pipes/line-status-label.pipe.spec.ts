import { LineStatusLabelPipe } from './line-status-label.pipe';

describe('LineStatusLabelPipe', () => {
  const pipe = new LineStatusLabelPipe();

  it('labels every line status', () => {
    expect(pipe.transform('ACCEPTED')).toBe('Accepted');
    expect(pipe.transform('NOT_ACCEPTED')).toBe('Not accepted');
    expect(pipe.transform('NOT_SUBMITTED')).toBe('No line');
  });

  it('returns an empty string when there is no status', () => {
    expect(pipe.transform(null)).toBe('');
  });
});
