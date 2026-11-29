/** One move of a calculation line. */
export interface LineMove {
  /** Machine-readable move, e.g. "e2e4" or "a7a8q". */
  uci: string;
  /** Standard algebraic notation, e.g. "Nf3" or "a8=Q+". */
  san: string;
  /** FEN after the move was played. */
  fenAfter: string;
}

/** The ordered moves a player entered, starting from the original position. */
export interface SubmittedLine {
  startFen: string;
  moves: LineMove[];
}
