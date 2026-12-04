import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { EvaluationResult, SessionSummary } from '../models/session.model';
import { ResultsPageComponent } from './results-page.component';

const SESSION: SessionSummary = {
  id: 7,
  status: 'COMPLETED',
  requestedPositionCount: 2,
  positionCount: 2,
  answeredCount: 2,
  createdAt: '2026-01-01T10:00:00Z',
  completedAt: '2026-01-01T10:10:00Z',
  configuration: { categories: [], difficulty: null, gamePhase: null },
};

const evaluation = (index: number, over: Partial<EvaluationResult>): EvaluationResult => ({
  id: index + 1,
  sessionPositionId: 100 + index,
  orderIndex: index,
  positionId: index + 1,
  userVerdict: 'EQUAL',
  confidence: 70,
  secondsSpent: 65,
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

describe('ResultsPageComponent', () => {
  let http: HttpTestingController;
  let harness: RouterTestingHarness;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ResultsPageComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([{ path: 'session/:id/results', component: ResultsPageComponent }]),
      ],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    harness = await RouterTestingHarness.create();
  });

  afterEach(() => http.verify());

  it('summarises the session and lists every answer', async () => {
    await harness.navigateByUrl('/session/7/results', ResultsPageComponent);
    http.expectOne('/api/sessions/7').flush(SESSION);
    http.expectOne('/api/sessions/7/evaluations').flush([
      evaluation(0, { correct: true, confidence: 80 }),
      evaluation(1, { correct: false, confidence: 60, correctVerdict: 'WHITE_BETTER' }),
    ]);
    await harness.fixture.whenStable();
    harness.detectChanges();

    const el = harness.routeNativeElement as HTMLElement;
    const text = el.textContent ?? '';
    expect(text).toContain('1 / 2');
    expect(text).toContain('50%'); // accuracy
    expect(text).toContain('70%'); // average confidence
    expect(text).toContain('more confident');
    expect(el.querySelectorAll('tbody tr').length).toBe(2);
    expect(text).toContain('No line');
    expect(text).toContain('0 / 0'); // lines accepted / submitted
  });

  it('points to the unfinished session instead of pretending it is complete', async () => {
    await harness.navigateByUrl('/session/7/results', ResultsPageComponent);
    http.expectOne('/api/sessions/7').flush({ ...SESSION, status: 'IN_PROGRESS', answeredCount: 1 });
    http.expectOne('/api/sessions/7/evaluations').flush([evaluation(0, {})]);
    await harness.fixture.whenStable();
    harness.detectChanges();

    const text = (harness.routeNativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('not finished');
    expect(text).toContain('1 of 2');
  });
});
