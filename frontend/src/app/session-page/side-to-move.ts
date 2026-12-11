export type Side = 'white' | 'black';

/** The side whose turn it is in a FEN. Anything unreadable counts as White. */
export function sideToMove(fen: string): Side {
  return fen.trim().split(/\s+/)[1] === 'b' ? 'black' : 'white';
}
