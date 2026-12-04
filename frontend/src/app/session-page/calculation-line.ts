import { Signal, WritableSignal, signal } from '@angular/core';
import { Chess } from 'chess.js';
import { LineMove } from '../models/submitted-line.model';

/** Who moves first in a FEN and which move number it is, for numbering a line. */
export function moveNumberInfo(fen: string): { blackFirst: boolean; firstMoveNumber: number } {
  const parts = fen.trim().split(/\s+/);
  return { blackFirst: parts[1] === 'b', firstMoveNumber: Number(parts[5]) || 1 };
}

/**
 * A calculation line entered by the player: legal moves only, starting from a fixed FEN.
 * The start position is never modified; undo() and reset() replay from it.
 * Pawn moves to the last rank promote to a queen in this first version.
 */
export class CalculationLine {
  readonly startFen: string;
  private chess: Chess;
  private readonly _moves = signal<LineMove[]>([]);
  private readonly _fen: WritableSignal<string>;

  readonly moves: Signal<LineMove[]> = this._moves.asReadonly();
  readonly fen: Signal<string>;

  constructor(startFen: string) {
    this.startFen = startFen;
    this.chess = new Chess(startFen);
    this._fen = signal(this.chess.fen());
    this.fen = this._fen.asReadonly();
  }

  /** Plays the move when it is legal and returns true; otherwise changes nothing and returns false. */
  tryMove(from: string, to: string): boolean {
    try {
      const move = this.chess.move({ from, to, promotion: 'q' });
      this._moves.update((moves) => [
        ...moves,
        { uci: from + to + (move.promotion ?? ''), san: move.san, fenAfter: this.chess.fen() },
      ]);
      this._fen.set(this.chess.fen());
      return true;
    } catch {
      return false;
    }
  }

  undo(): void {
    if (this.chess.undo()) {
      this._moves.update((moves) => moves.slice(0, -1));
      this._fen.set(this.chess.fen());
    }
  }

  reset(): void {
    this.chess = new Chess(this.startFen);
    this._moves.set([]);
    this._fen.set(this.chess.fen());
  }
}

/**
 * The FEN reached by playing UCI moves from a start FEN, used to preview a revealed reference
 * line. Stops at the first move chess.js rejects, so a bad line never breaks the board.
 */
export function fenAfterUci(startFen: string, uciMoves: readonly string[]): string {
  const chess = new Chess(startFen);
  for (const uci of uciMoves) {
    try {
      chess.move({ from: uci.slice(0, 2), to: uci.slice(2, 4), promotion: uci[4] });
    } catch {
      break;
    }
  }
  return chess.fen();
}
