import { CatalogPosition } from './catalog-position.model';
import { Verdict } from './verdict.model';

export type SessionStatus = 'IN_PROGRESS' | 'COMPLETED';

/** A training session as the backend returns it (GET /api/sessions, /api/sessions/{id}). */
export interface SessionSummary {
  id: number;
  status: SessionStatus;
  requestedPositionCount: number;
  positionCount: number;
  answeredCount: number;
  createdAt: string;
  completedAt: string | null;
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
}
