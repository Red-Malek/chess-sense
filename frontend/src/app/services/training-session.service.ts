import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, forkJoin, tap } from 'rxjs';
import { Answer } from '../models/answer.model';
import {
  EvaluationResult,
  EvaluationSubmission,
  LineMoveView,
  SessionCreateRequest,
  SessionPositionView,
  SessionSummary,
} from '../models/session.model';
import { SubmittedLine } from '../models/submitted-line.model';
import { problemDetail } from './problem-detail';

/** Optional extras sent with an answer. The line is sent as UCI moves and checked by the server. */
export interface SubmitExtras {
  line?: SubmittedLine;
  seconds?: number;
}

/**
 * State and API access for one training session on the server.
 * Reference answers only ever arrive inside an accepted EvaluationResult.
 */
@Injectable({ providedIn: 'root' })
export class TrainingSessionService {
  private readonly http = inject(HttpClient);

  readonly session = signal<SessionSummary | null>(null);
  /** Accepted answers keyed by the position's 0-based order index. */
  readonly results = signal<Record<number, EvaluationResult>>({});
  readonly currentIndex = signal(0);
  readonly loading = signal(false);
  readonly positionLoading = signal(false);
  readonly submitting = signal(false);
  readonly error = signal<string | null>(null);
  readonly submitError = signal<string | null>(null);

  readonly history = signal<SessionSummary[]>([]);
  readonly historyLoading = signal(false);
  readonly historyError = signal<string | null>(null);

  private readonly _positions = signal<Record<number, SessionPositionView>>({});

  readonly total = computed(() => this.session()?.positionCount ?? 0);
  readonly current = computed(() => this._positions()[this.currentIndex()]);
  readonly currentResult = computed(() => this.results()[this.currentIndex()]);
  readonly resultList = computed(() =>
    Object.values(this.results()).sort((a, b) => a.orderIndex - b.orderIndex),
  );

  create(request: SessionCreateRequest): Observable<SessionSummary> {
    return this.http.post<SessionSummary>('/api/sessions', request);
  }

  /** Ends a session early. Answers already given are kept and still count in the progress. */
  abandon(id: number): Observable<SessionSummary> {
    return this.http.post<SessionSummary>(`/api/sessions/${id}/abandon`, {}).pipe(
      tap((ended) => {
        if (this.session()?.id === ended.id) this.session.set(ended);
      }),
    );
  }

  /**
   * Loads a session with its answers and resumes at the first unanswered position.
   * The results page passes withPosition = false because it needs no board.
   */
  open(id: number, withPosition = true): void {
    this.reset();
    this.loading.set(true);
    forkJoin({
      session: this.http.get<SessionSummary>(`/api/sessions/${id}`),
      evaluations: this.http.get<EvaluationResult[]>(`/api/sessions/${id}/evaluations`),
    }).subscribe({
      next: ({ session, evaluations }) => {
        this.session.set(session);
        this.results.set(Object.fromEntries(evaluations.map((e) => [e.orderIndex, e])));
        this.currentIndex.set(this.firstUnanswered(session.positionCount));
        this.loading.set(false);
        if (withPosition) this.loadPosition(this.currentIndex());
      },
      error: (err: HttpErrorResponse) => {
        this.error.set(err.status === 404 ? 'Session not found.' : 'Could not load this session.');
        this.loading.set(false);
      },
    });
  }

  loadPosition(index: number): void {
    const session = this.session();
    if (!session || this._positions()[index]) return;
    this.positionLoading.set(true);
    this.http.get<SessionPositionView>(`/api/sessions/${session.id}/positions/${index}`).subscribe({
      next: (view) => {
        this._positions.update((all) => ({ ...all, [index]: view }));
        this.positionLoading.set(false);
      },
      error: () => {
        this.error.set('Could not load this position.');
        this.positionLoading.set(false);
      },
    });
  }

  go(step: -1 | 1): void {
    const last = Math.max(this.total() - 1, 0);
    const next = Math.min(Math.max(this.currentIndex() + step, 0), last);
    this.currentIndex.set(next);
    this.loadPosition(next);
  }

  submit(view: SessionPositionView, answer: Pick<Answer, 'verdict' | 'confidence'>, extras: SubmitExtras = {}): void {
    this.submitting.set(true);
    this.submitError.set(null);
    const body: EvaluationSubmission = {
      verdict: answer.verdict,
      confidence: answer.confidence,
      secondsSpent: extras.seconds,
    };
    const moves = extras.line?.moves ?? [];
    if (moves.length) body.line = moves.map((m) => m.uci);
    this.http
      .post<EvaluationResult>(`/api/session-positions/${view.sessionPositionId}/evaluation`, body)
      .subscribe({
        next: (result) => {
          this.results.update((all) => ({ ...all, [result.orderIndex]: result }));
          this._positions.update((all) => ({
            ...all,
            [result.orderIndex]: { ...view, answered: true },
          }));
          this.session.update((s) =>
            s
              ? {
                  ...s,
                  answeredCount: s.answeredCount + 1,
                  status: result.sessionCompleted ? 'COMPLETED' : s.status,
                }
              : s,
          );
          this.submitting.set(false);
        },
        error: (err: HttpErrorResponse) => {
          // 400 carries the server's reason, e.g. which move of the line is illegal
          this.submitError.set(
            err.status === 409
              ? 'This position was already answered.'
              : (problemDetail(err) ?? 'Could not submit your answer. Try again.'),
          );
          this.submitting.set(false);
        },
      });
  }

  /** The line the server stored for an answered position (empty when none was submitted). */
  lineFor(index: number): LineMoveView[] {
    return this.results()[index]?.submittedLine ?? [];
  }

  loadHistory(): void {
    this.historyLoading.set(true);
    this.historyError.set(null);
    this.http.get<SessionSummary[]>('/api/sessions').subscribe({
      next: (sessions) => {
        this.history.set(sessions);
        this.historyLoading.set(false);
      },
      error: () => {
        this.historyError.set('Could not load your sessions.');
        this.historyLoading.set(false);
      },
    });
  }

  private firstUnanswered(total: number): number {
    for (let i = 0; i < total; i++) {
      if (!this.results()[i]) return i;
    }
    return Math.max(total - 1, 0);
  }

  private reset(): void {
    this.session.set(null);
    this.results.set({});
    this.currentIndex.set(0);
    this.error.set(null);
    this.submitError.set(null);
    this.submitting.set(false);
    this.positionLoading.set(false);
    this._positions.set({});
  }
}
