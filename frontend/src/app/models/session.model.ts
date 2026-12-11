import { CatalogPosition } from './catalog-position.model';
import { Verdict } from './verdict.model';

export type SessionStatus = 'IN_PROGRESS' | 'COMPLETED' | 'ABANDONED';

/** Filters a session was created with. Empty list / null = unrestricted. */
export interface SessionConfiguration {
  categories: { id: number; name: string; description: string | null }[];
  difficulty: 'EASY' | 'INTERMEDIATE' | 'ADVANCED' | null;
  gamePhase: 'OPENING' | 'MIDDLEGAME' | 'ENDGAME' | null;
}

/** A training session as the backend returns it (GET /api/sessions, /api/sessions/{id}). */
export interface SessionSummary {
  id: number;
  status: SessionStatus;
  requestedPositionCount: number;
  positionCount: number;
  answeredCount: number;
  createdAt: string;
  completedAt: string | null;
  configuration: SessionConfiguration;
}

/** Body of POST /api/sessions. Omitted filters mean "unrestricted". */
export interface SessionCreateRequest {
  categoryIds?: number[];
  difficulty?: 'EASY' | 'INTERMEDIATE' | 'ADVANCED';
  gamePhase?: 'OPENING' | 'MIDDLEGAME' | 'ENDGAME';
  count: number;
}

/** One position of a session. The position never carries a reference answer. */
export interface SessionPositionView {
  sessionPositionId: number;
  orderIndex: number;
  total: number;
  answered: boolean;
  position: CatalogPosition;
}

/** Body of POST /api/session-positions/{id}/evaluation. */
export interface EvaluationSubmission {
  verdict: Verdict;
  confidence: number;
  secondsSpent?: number;
  /** Optional calculation line as UCI moves from the position FEN. Omitted = no line. */
  line?: string[];
}

/** Outcome of comparing the submitted line with the accepted reference lines. */
export type LineStatus = 'NOT_SUBMITTED' | 'ACCEPTED' | 'NOT_ACCEPTED';

/** One ply of a line as the backend returns it. */
export interface LineMoveView {
  uci: string;
  san: string;
  /** FEN after the move; present for the player's own line, null for reference lines. */
  fenAfter: string | null;
}

/** An accepted reference line of a position, revealed only after submission. */
export interface ReferenceLineView {
  index: number;
  moves: LineMoveView[];
  comment: string | null;
}

/** An accepted answer together with the revealed reference answer. */
export interface EvaluationResult {
  id: number;
  sessionPositionId: number;
  orderIndex: number;
  positionId: number;
  userVerdict: Verdict;
  confidence: number;
  secondsSpent: number | null;
  submittedAt: string;
  correctVerdict: Verdict;
  correct: boolean;
  explanation: string;
  sessionCompleted: boolean;
  /** Independent of `correct`: whether the submitted line matched a reference line. */
  lineStatus: LineStatus;
  /** The player's line as stored by the server; empty when none was submitted. */
  submittedLine: LineMoveView[];
  matchedReferenceLineIndex: number | null;
  referenceLines: ReferenceLineView[];
  /** Wrong verdict but accepted line: the reference data may need review. */
  referenceReviewSuggested: boolean;
}
