import { sideToMove } from './side-to-move';

describe('sideToMove', () => {
  it('reads White from the active-colour field', () => {
    expect(sideToMove('rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1')).toBe('white');
  });

  it('reads Black from the active-colour field', () => {
    expect(sideToMove('rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1')).toBe('black');
  });

  it('tolerates extra whitespace and falls back to White', () => {
    expect(sideToMove('  8/8/8/8/8/8/8/K6k   b  - - 0 1 ')).toBe('black');
    expect(sideToMove('')).toBe('white');
  });
});
