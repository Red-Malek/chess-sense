import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component, input } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { BoardViewComponent } from '../board-view/board-view.component';
import {
  EvaluationResult,
  SessionPositionView,
  SessionSummary,
} from '../models/session.model';
import { SessionPageComponent } from './session-page.component';

/** Stands in for the real board so the tests do not need to render SVG. */
@Component({ selector: 'app-board-view', template: '' })
class BoardStubComponent {
  readonly fen = input.required<string>();
  readonly interactive = input(false);
  readonly tryMove = input<(from: string, to: string) => boolean>(() => false);
}

/** Empty pages the router can navigate to in these tests. */
@Component({ template: '' })
class RoutedStubComponent {}

const START = 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1';
const SECOND = '8/8/8/8/8/5k2/8/K1N5 w - - 0 1';
const AFTER_E4 = 'rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1';

const SESSION: SessionSummary = {
  id: 7,
  status: 'IN_PROGRESS',
  requestedPositionCount: 2,
  positionCount: 2,
  answeredCount: 0,
  createdAt: '2026-01-01T10:00:00Z',
  completedAt: null,
  configuration: { categories: [], difficulty: null, gamePhase: null },
};

const view = (index: number): SessionPositionView => ({
  sessionPositionId: 100 + index,
  orderIndex: index,
  total: 2,
  answered: false,
  position: {
    id: index + 1,
    fen: index === 0 ? START : SECOND,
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
  userVerdict: 'WHITE_BETTER',
  confidence: 80,
  secondsSpent: 5,
  submittedAt: '2026-01-01T10:01:00Z',
  correctVerdict: 'EQUAL',
  correct: false,
  explanation: 'Material is level.',
  sessionCompleted: false,
  lineStatus: 'NOT_SUBMITTED',
  submittedLine: [],
  matchedReferenceLineIndex: null,
  referenceLines: [],
  referenceReviewSuggested: false,
  ...over,
});

describe('SessionPageComponent', () => {
  let http: HttpTestingController;
  let harness: RouterTestingHarness;

  const el = () => harness.routeNativeElement as HTMLElement;
  const text = () => el().textContent ?? '';
  const board = () =>
    harness.fixture.debugElement.query(By.directive(BoardStubComponent))
      .componentInstance as BoardStubComponent;
  const button = (label: string) =>
    Array.from(el().querySelectorAll('button')).find((b) =>
      (b.textContent ?? '').includes(label),
    ) as HTMLButtonElement;
  const settle = async () => {
    await harness.fixture.whenStable();
    harness.detectChanges();
  };

  /** Opens /session/7 and answers the three requests the page makes. */
  async function open(answered: EvaluationResult[] = [], firstIndex = 0, summary = SESSION) {
    await harness.navigateByUrl('/session/7', SessionPageComponent);
    http.expectOne('/api/sessions/7').flush(summary);
    http.expectOne('/api/sessions/7/evaluations').flush(answered);
    http.expectOne(`/api/sessions/7/positions/${firstIndex}`).flush(view(firstIndex));
    await settle();
  }

  /** Chooses "White is better" at 80% and presses "Lock answer". */
  async function lockAnswer() {
    el().querySelectorAll<HTMLInputElement>('input[type="radio"]')[0].click();
    const range = el().querySelector<HTMLInputElement>('input[type="range"]')!;
    range.value = '80';
    range.dispatchEvent(new Event('input'));
    range.click();
    await settle();
    button('Lock answer').click();
    await settle();
  }

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [SessionPageComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([
          { path: 'session/:id', component: SessionPageComponent },
          { path: 'setup', component: RoutedStubComponent },
          { path: 'history', component: RoutedStubComponent },
        ]),
      ],
    })
      .overrideComponent(SessionPageComponent, {
        remove: { imports: [BoardViewComponent] },
        add: { imports: [BoardStubComponent] },
      })
      .compileComponents();
    http = TestBed.inject(HttpTestingController);
    harness = await RouterTestingHarness.create();
  });

  afterEach(() => http.verify());

  it('starts by asking for an evaluation of the first position', async () => {
    await open();
    expect(board().fen()).toBe(START);
    expect(board().interactive()).toBe(false);
    expect(text()).toContain('Evaluate this position');
    expect(text()).toContain('Position 1 of 2');
    expect(button('Lock answer')).toBeTruthy();
    expect(button('Previous').disabled).toBe(true);
    expect(button('Next').disabled).toBe(true);
  });

  it('resumes at the first unanswered position', async () => {
    await open([evaluation(0)], 1, { ...SESSION, answeredCount: 1 });
    expect(text()).toContain('Position 2 of 2');
    expect(board().fen()).toBe(SECOND);
  });

  it('shows an error for a malformed session id', async () => {
    await harness.navigateByUrl('/session/abc', SessionPageComponent);
    await settle();
    expect(text()).toContain('Session not found.');
  });

  it('locking the answer unlocks the board and sends nothing to the server yet', async () => {
    await open();
    await lockAnswer();
    expect(text()).toContain('Now prove it');
    expect(text()).toContain('White is better');
    expect(text()).toContain('80%');
    expect(board().interactive()).toBe(true);
    expect(button('Submit evaluation').disabled).toBe(true);
    expect(button('Next').disabled).toBe(true);
    expect(text()).not.toContain('Material is level.');
    http.expectNone('/api/session-positions/100/evaluation');
  });

  it('accepts legal moves, rejects illegal ones and lists the line', async () => {
    await open();
    await lockAnswer();
    expect(board().tryMove()('a1', 'a5')).toBe(false);
    expect(board().tryMove()('e2', 'e4')).toBe(true);
    await settle();
    expect(board().fen()).toContain('4P3');
    expect(text()).toContain('e4');
    expect(button('Submit evaluation').disabled).toBe(false);
  });

  it('submits the answer, reveals the reference and allows moving on', async () => {
    await open();
    await lockAnswer();
    board().tryMove()('e2', 'e4');
    await settle();
    button('Submit evaluation').click();

    const req = http.expectOne('/api/session-positions/100/evaluation');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(
      expect.objectContaining({ verdict: 'WHITE_BETTER', confidence: 80, line: ['e2e4'] }),
    );
    req.flush(
      evaluation(0, {
        lineStatus: 'NOT_ACCEPTED',
        submittedLine: [{ uci: 'e2e4', san: 'e4', fenAfter: AFTER_E4 }],
        referenceLines: [
          { index: 0, moves: [{ uci: 'd2d4', san: 'd4', fenAfter: null }], comment: 'Main line' },
        ],
      }),
    );
    await settle();

    expect(text()).toContain('Evaluation recorded');
    expect(text()).toContain('Not quite');
    expect(text()).toContain('does not match any accepted reference line');
    expect(text()).toContain('Main line');
    expect(text()).toContain('Reference answer: Equal');
    expect(text()).toContain('Material is level.');
    expect(board().interactive()).toBe(false);
    expect(board().fen()).toContain('4P3');

    button('Next').click();
    http.expectOne('/api/sessions/7/positions/1').flush(view(1));
    await settle();
    expect(text()).toContain('Position 2 of 2');
    expect(text()).toContain('Evaluate this position');
    expect(board().fen()).toBe(SECOND);
  });

  it('submits without a line when the proof is skipped', async () => {
    await open();
    await lockAnswer();
    button('Skip proof').click();
    http.expectOne('/api/session-positions/100/evaluation').flush(evaluation(0));
    await settle();
    expect(text()).toContain('No line was entered for this position.');
  });

  it('keeps the proof stage and shows a message when the submission fails', async () => {
    await open();
    await lockAnswer();
    button('Skip proof').click();
    http
      .expectOne('/api/session-positions/100/evaluation')
      .flush(null, { status: 500, statusText: 'Server Error' });
    await settle();

    expect(text()).toContain('Could not submit your answer');
    expect(text()).toContain('Now prove it');
    expect(button('Skip proof').disabled).toBe(false);
  });

  it('offers the results once the last answer completes the session', async () => {
    await open();
    await lockAnswer();
    button('Skip proof').click();
    http
      .expectOne('/api/session-positions/100/evaluation')
      .flush(evaluation(0, { sessionCompleted: true }));
    await settle();
    expect(text()).toContain('See results');
  });

  it('undo and reset take moves back', async () => {
    await open();
    await lockAnswer();
    board().tryMove()('e2', 'e4');
    board().tryMove()('e7', 'e5');
    await settle();
    button('Undo').click();
    await settle();
    expect(board().fen()).toContain('4P3');
    expect(board().fen()).not.toContain('4p3');
    button('Reset').click();
    await settle();
    expect(board().fen().split(' ')[0]).toBe(START.split(' ')[0]);
    expect(button('Submit evaluation').disabled).toBe(true);
  });

  it('reports an accepted line separately from the verdict and previews reference lines', async () => {
    await open();
    await lockAnswer();
    board().tryMove()('d2', 'd4');
    await settle();
    button('Submit evaluation').click();
    http.expectOne('/api/session-positions/100/evaluation').flush(
      evaluation(0, {
        correct: false,
        lineStatus: 'ACCEPTED',
        matchedReferenceLineIndex: 1,
        referenceReviewSuggested: true,
        submittedLine: [{ uci: 'd2d4', san: 'd4', fenAfter: 'x' }],
        referenceLines: [
          { index: 0, moves: [{ uci: 'e2e4', san: 'e4', fenAfter: null }], comment: null },
          { index: 1, moves: [{ uci: 'd2d4', san: 'd4', fenAfter: null }], comment: null },
        ],
      }),
    );
    await settle();

    expect(text()).toContain('Verdict: Not quite');
    expect(text()).toContain('Your line matches accepted line 2.');
    expect(text()).toContain('flagged for review');

    button('Show on board').click();
    await settle();
    expect(board().fen()).toContain('4P3'); // line 1: 1.e4
    expect(button('Hide on board')).toBeTruthy();
  });

  it('shows which side is to move', async () => {
    await open();
    expect(text()).toContain('White to move');
  });

  describe('leaving the session', () => {
    const backArrow = () => el().querySelector<HTMLButtonElement>('button.back')!;

    it('asks for confirmation and keeps playing when cancelled', async () => {
      await open();
      backArrow().click();
      await settle();
      expect(text()).toContain('End this session?');
      expect(text()).toContain('0 of 2 positions');

      button('Keep playing').click();
      await settle();
      expect(text()).not.toContain('End this session?');
      http.expectNone('/api/sessions/7/abandon');
    });

    it('ends the session on the server and goes to the setup page', async () => {
      await open();
      backArrow().click();
      await settle();
      button('End session').click();

      const req = http.expectOne('/api/sessions/7/abandon');
      expect(req.request.method).toBe('POST');
      req.flush({ ...SESSION, status: 'ABANDONED' });
      await settle();

      expect(TestBed.inject(Router).url).toBe('/setup');
    });

    it('stays on the page and says so when ending fails', async () => {
      await open();
      backArrow().click();
      await settle();
      button('End session').click();
      http
        .expectOne('/api/sessions/7/abandon')
        .flush(null, { status: 500, statusText: 'Server Error' });
      await settle();

      expect(text()).toContain('Could not end the session');
      expect(TestBed.inject(Router).url).toBe('/session/7');
      expect(button('End session').disabled).toBe(false);
    });

    it('goes straight back to the history when the session is already finished', async () => {
      await open([], 0, { ...SESSION, status: 'COMPLETED' });
      backArrow().click();
      await settle();

      expect(text()).not.toContain('End this session?');
      expect(TestBed.inject(Router).url).toBe('/history');
    });
  });

  it('says so when no line was submitted', async () => {
    await open();
    await lockAnswer();
    button('Skip proof').click();
    const req = http.expectOne('/api/session-positions/100/evaluation');
    expect(req.request.body.line).toBeUndefined();
    req.flush(evaluation(0));
    await settle();
    expect(text()).toContain('You did not submit a calculation line.');
  });
});
