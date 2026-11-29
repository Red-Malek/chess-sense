import { ClockPipe } from './clock.pipe';

describe('ClockPipe', () => {
  const pipe = new ClockPipe();

  it('formats seconds as mm:ss', () => {
    expect(pipe.transform(0)).toBe('00:00');
    expect(pipe.transform(76)).toBe('01:16');
    expect(pipe.transform(3599)).toBe('59:59');
  });

  it('adds hours from one hour on', () => {
    expect(pipe.transform(3600)).toBe('1:00:00');
    expect(pipe.transform(3725)).toBe('1:02:05');
  });

  it('treats missing, negative and fractional values safely', () => {
    expect(pipe.transform(null)).toBe('00:00');
    expect(pipe.transform(undefined)).toBe('00:00');
    expect(pipe.transform(-5)).toBe('00:00');
    expect(pipe.transform(9.9)).toBe('00:09');
  });
});
