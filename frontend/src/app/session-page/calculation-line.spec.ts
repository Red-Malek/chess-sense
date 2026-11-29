import { CalculationLine, moveNumberInfo } from './calculation-line';

const START = 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1';

describe('CalculationLine', () => {
  it('accepts a legal move and records UCI, SAN and the resulting FEN', () => {
    const line = new CalculationLine(START);
    expect(line.tryMove('e2', 'e4')).toBe(true);
    expect(line.moves()).toHaveLength(1);
    expect(line.moves()[0].uci).toBe('e2e4');
    expect(line.moves()[0].san).toBe('e4');
    expect(line.moves()[0].fenAfter).toBe(line.fen());
    expect(line.fen()).toContain('4P3');
  });

  it('rejects illegal moves and moves of the wrong side without changing anything', () => {
    const line = new CalculationLine(START);
    const before = line.fen();
    expect(line.tryMove('e2', 'e5')).toBe(false);
    expect(line.tryMove('e7', 'e5')).toBe(false);
    expect(line.tryMove('a1', 'a5')).toBe(false);
    expect(line.moves()).toHaveLength(0);
    expect(line.fen()).toBe(before);
  });

  it('keeps moves in order across both sides', () => {
    const line = new CalculationLine(START);
    line.tryMove('e2', 'e4');
    line.tryMove('e7', 'e5');
    line.tryMove('g1', 'f3');
    expect(line.moves().map((m) => m.san)).toEqual(['e4', 'e5', 'Nf3']);
  });

  it('undo takes back the last move', () => {
    const line = new CalculationLine(START);
    const initial = line.fen();
    line.tryMove('e2', 'e4');
    line.undo();
    expect(line.moves()).toHaveLength(0);
    expect(line.fen()).toBe(initial);
    line.undo();
    expect(line.moves()).toHaveLength(0);
  });

  it('reset restores the original position and never alters startFen', () => {
    const line = new CalculationLine(START);
    const initial = line.fen();
    line.tryMove('e2', 'e4');
    line.tryMove('e7', 'e5');
    line.reset();
    expect(line.moves()).toHaveLength(0);
    expect(line.fen()).toBe(initial);
    expect(line.startFen).toBe(START);
  });

  it('works when Black is to move in the original position', () => {
    const line = new CalculationLine('rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1');
    expect(line.tryMove('e2', 'e4')).toBe(false);
    expect(line.tryMove('e7', 'e5')).toBe(true);
  });

  it('promotes to a queen automatically', () => {
    const line = new CalculationLine('8/P6k/8/8/8/8/8/K7 w - - 0 1');
    expect(line.tryMove('a7', 'a8')).toBe(true);
    expect(line.moves()[0].uci).toBe('a7a8q');
    expect(line.moves()[0].san).toContain('=Q');
  });
});

describe('moveNumberInfo', () => {
  it('reads the side to move and the move number from a FEN', () => {
    expect(moveNumberInfo(START)).toEqual({ blackFirst: false, firstMoveNumber: 1 });
    expect(moveNumberInfo('8/8/8/8/8/8/8/K6k b - - 3 27')).toEqual({
      blackFirst: true,
      firstMoveNumber: 27,
    });
  });
});
