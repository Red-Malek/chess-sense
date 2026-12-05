import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import {
  EvaluationResult,
  SessionPositionView,
  SessionSummary,
} from '../models/session.model';
import { TrainingSessionService } from './training-session.service';

const session = (over: Partial<SessionSummary> = {}): SessionSummary => ({
  id: 7,
  status: 'IN_PROGRESS',
  requestedPositionCount: 3,
  positionCount: 3,
  answeredCount: 0,
  createdAt: '2026-01-01T10:00:00Z',
  completedAt: null,
  configuration: { categories: [], difficulty: null, gamePhase: null },
  ...over,
});

const view = (index: number): SessionPositionView => ({
  sessionPositionId: 100 + index,
  orderIndex: index,
  total: 3,
  answered: false,
  position: {
    id: index + 1,
    fen: `fen-${index}`,
    difficulty: 'EASY',
    gamePhase: 'OPENING',
    categories: [],
  },
});

const evaluation = (index: number, over: Partial<EvaluationResult> = {}): EvaluationResult => ({
  id: index + 1,
  sessionPositionId: 100 + index,
  orderIndex: index,
  positionId: index + 1,
  userVerdict: 'EQUAL',
  confidence: 70,
  secondsSpent: 10,
  submittedAt: '2026-01-01T10:01:00Z',
  correctVerdict: 'EQUAL',
  correct: true,
  explanation: 'Because.',
  sessionCompleted: false,
  lineStatus: 'NOT_SUBMITTED',
  submittedLine: [],
  matchedReferenceLineIndex: null,
  referenceLines: [],
  referenceReviewSuggested: false,
  ...over,
});

describe('TrainingSessionService', () => {
  let service: TrainingSessionService;
  let http: HttpTestingController;

  /** Opens session 7 without a position request, answering the given orderIndexes. */
  function openWith(answered: number[]) {
    service.open(7, false);
    http.expectOne('/api/sessions/7').flush(session({ answeredCount: answered.length }));
    http.expectOne('/api/sessions/7/evaluations').flush(answered.map((i) => evaluation(i)));
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(TrainingSessionService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('creates a session with POST /api/sessions', () => {
    let created: SessionSummary | undefined;
    service.create({ count: 5, difficulty: 'EASY' }).subscribe((s) => (created = s));

    const req = http.expectOne('/api/sessions');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ count: 5, difficulty: 'EASY' });
    req.flush(session());
    expect(created?.id).toBe(7);
  });

  it('opens a session and resumes at the first unanswered position', () => {
    service.open(7);
    expect(service.loading()).toBe(true);
    http.expectOne('/api/sessions/7').flush(session({ answeredCount: 1 }));
    http.expectOne('/api/sessions/7/evaluations').flush([evaluation(0)]);

    expect(service.loading()).toBe(false);
    expect(service.currentIndex()).toBe(1);
    http.expectOne('/api/sessions/7/positions/1').flush(view(1));
    expect(service.current()?.position.fen).toBe('fen-1');
  });

  it('does not request a position when asked not to', () => {
    openWith([0]);
    expect(service.current()).toBeUndefined();
    expect(service.resultList().map((r) => r.orderIndex)).toEqual([0]);
  });

  it('reports a missing session', () => {
    service.open(9, false);
    http.expectOne('/api/sessions/9/evaluations').flush([]);
    http.expectOne('/api/sessions/9').flush(null, { status: 404, statusText: 'Not Found' });

    expect(service.error()).toBe('Session not found.');
    expect(service.loading()).toBe(false);
  });

  it('moves between positions, loads each once and stays inside the session', () => {
    openWith([]);
    service.loadPosition(0);
    http.expectOne('/api/sessions/7/positions/0').flush(view(0));

    service.go(1);
    http.expectOne('/api/sessions/7/positions/1').flush(view(1));
    service.go(1);
    http.expectOne('/api/sessions/7/positions/2').flush(view(2));
    expect(service.currentIndex()).toBe(2);

    service.go(1); // already on the last position
    expect(service.currentIndex()).toBe(2);
    service.go(-1); // cached, no request
    expect(service.currentIndex()).toBe(1);
    expect(service.current()?.position.fen).toBe('fen-1');
  });

  it('records an accepted answer and completes the session on the last one', () => {
    openWith([0, 1]);
    service.loadPosition(2);
    http.expectOne('/api/sessions/7/positions/2').flush(view(2));
    const line = { startFen: 'fen-2', moves: [{ uci: 'e2e4', san: 'e4', fenAfter: 'after' }] };

    service.submit(view(2), { verdict: 'EQUAL', confidence: 60 }, { line, seconds: 9 });
    expect(service.submitting()).toBe(true);
    const req = http.expectOne('/api/session-positions/102/evaluation');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      verdict: 'EQUAL',
      confidence: 60,
      secondsSpent: 9,
      line: ['e2e4'],
    });
    req.flush(
      evaluation(2, {
        sessionCompleted: true,
        lineStatus: 'ACCEPTED',
        submittedLine: [{ uci: 'e2e4', san: 'e4', fenAfter: 'after' }],
        matchedReferenceLineIndex: 0,
      }),
    );

    expect(service.submitting()).toBe(false);
    expect(service.currentResult()?.orderIndex).toBe(2);
    expect(service.session()?.answeredCount).toBe(3);
    expect(service.session()?.status).toBe('COMPLETED');
    expect(service.lineFor(2)).toEqual([{ uci: 'e2e4', san: 'e4', fenAfter: 'after' }]);
    expect(service.currentResult()?.lineStatus).toBe('ACCEPTED');
    expect(service.current()?.answered).toBe(true);
  });

  it('sends no line field when no move was entered', () => {
    openWith([]);
    service.submit(view(0), { verdict: 'EQUAL', confidence: 60 }, { seconds: 3 });
    const req = http.expectOne('/api/session-positions/100/evaluation');
    expect(req.request.body).toEqual({ verdict: 'EQUAL', confidence: 60, secondsSpent: 3 });
    req.flush(evaluation(0));
    expect(service.lineFor(0)).toEqual([]);
  });

  it('shows the server reason when a line is rejected', () => {
    openWith([]);
    service.submit(view(0), { verdict: 'EQUAL', confidence: 60 });
    http
      .expectOne('/api/session-positions/100/evaluation')
      .flush(
        { detail: 'Calculation line rejected: Move 2 (e2e4) is not legal in this position' },
        { status: 400, statusText: 'Bad Request' },
      );
    expect(service.submitError()).toContain('Move 2');
    expect(service.currentResult()).toBeUndefined();
  });

  it('keeps the position unanswered when the submission fails', () => {
    openWith([]);
    service.loadPosition(0);
    http.expectOne('/api/sessions/7/positions/0').flush(view(0));

    service.submit(view(0), { verdict: 'EQUAL', confidence: 60 });
    http
      .expectOne('/api/session-positions/100/evaluation')
      .flush(null, { status: 500, statusText: 'Server Error' });

    expect(service.currentResult()).toBeUndefined();
    expect(service.submitError()).toBe('Could not submit your answer. Try again.');
    expect(service.submitting()).toBe(false);
  });

  it('ends a session early with POST /api/sessions/{id}/abandon and updates the open session', () => {
    openWith([0]);
    let ended: SessionSummary | undefined;
    service.abandon(7).subscribe((s) => (ended = s));

    const req = http.expectOne('/api/sessions/7/abandon');
    expect(req.request.method).toBe('POST');
    req.flush(session({ status: 'ABANDONED', answeredCount: 1 }));

    expect(ended?.status).toBe('ABANDONED');
    expect(service.session()?.status).toBe('ABANDONED');
    expect(service.results()[0]).toBeDefined(); // the answers are kept
  });

  it('loads the history', () => {
    service.loadHistory();
    expect(service.historyLoading()).toBe(true);
    http.expectOne('/api/sessions').flush([session({ id: 2 }), session({ id: 1 })]);

    expect(service.history().map((s) => s.id)).toEqual([2, 1]);
    expect(service.historyLoading()).toBe(false);
    expect(service.historyError()).toBeNull();
  });
});
