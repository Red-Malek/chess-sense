import { ChessPosition } from './chess-position.model';

export interface PositionCategory {
  id: number;
  name: string;
  description: string | null;
}

/**
 * A position as the backend serves it to players (GET /api/positions).
 * It carries the filterable metadata but never a verdict or an explanation.
 */
export interface CatalogPosition extends ChessPosition {
  difficulty: 'EASY' | 'INTERMEDIATE' | 'ADVANCED';
  gamePhase: 'OPENING' | 'MIDDLEGAME' | 'ENDGAME';
  categories: PositionCategory[];
}
