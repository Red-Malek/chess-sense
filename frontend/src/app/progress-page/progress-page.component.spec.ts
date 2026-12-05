import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Progress } from '../models/progress.model';
import { ProgressPageComponent } from './progress-page.component';

const bucket = (min: number, max: number, count: number, conf: number | null, acc: number | null) => ({
  minConfidence: min,
  maxConfidence: max,
  count,
  correct: 0,
  averageConfidence: conf,
  accuracy: acc,
  gap: conf === null || acc === null ? null : conf - acc,
  label: count >= 5 ? ('OVERCONFIDENT' as const) : ('INSUFFICIENT_DATA' as const),
});

const PROGRESS: Progress = {
  totals: {
    completedSessions: 3,
    inProgressSessions: 1,
    evaluatedPositions: 20,
    correct: 14,
    accuracy: 70,
    averageConfidence: 83,
    calibrationGap: 13,
    calibrationLabel: 'OVERCONFIDENT',
    brierScore: 0.412,
    linesSubmitted: 10,
    linesAccepted: 4,
    lineAcceptanceRate: 40,
    averageSecondsSpent: 55.5,
  },
  calibration: [
    bucket(50, 59, 0, null, null),
    bucket(60, 69, 0, null, null),
    bucket(70, 79, 0, null, null),
    bucket(80, 89, 20, 83, 70),
    bucket(90, 100, 0, null, null),
  ],
  byCategory: [
    { key: 'Tactical', count: 20, correct: 14, accuracy: 70, averageConfidence: 83, gap: 13, label: 'OVERCONFIDENT', linesSubmitted: 10, linesAccepted: 4 },
  ],
  byDifficulty: [
    { key: 'INTERMEDIATE', count: 20, correct: 14, accuracy: 70, averageConfidence: 83, gap: 13, label: 'OVERCONFIDENT', linesSubmitted: 10, linesAccepted: 4 },
  ],
  byGamePhase: [],
  timeline: [
    { sessionId: 4, lastAnsweredAt: '2026-02-01T10:00:00Z', count: 10, accuracy: 60, averageConfidence: 80, gap: 20, cumulativeAccuracy: 60 },
    { sessionId: 5, lastAnsweredAt: '2026-02-03T10:00:00Z', count: 10, accuracy: 80, averageConfidence: 86, gap: 6, cumulativeAccuracy: 70 },
  ],
  thresholds: { wellCalibratedWithin: 5, minimumOverall: 10, minimumPerGroup: 5 },
};

describe('ProgressPageComponent', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<ProgressPageComponent>;
  const text = () => (fixture.nativeElement as HTMLElement).textContent ?? '';

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ProgressPageComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ProgressPageComponent);
  });

  afterEach(() => http.verify());

  it('shows the backend statistics', async () => {
    http.expectOne('/api/progress').flush(PROGRESS);
    await fixture.whenStable();

    expect(text()).toContain('70%');
    expect(text()).toContain('+13 pts');
    expect(text()).toContain('overconfident by 13 points');
    expect(text()).toContain('4 of 10 submitted');
    expect(text()).toContain('80–89%');
    expect(text()).toContain('20 answers');
    expect(text()).toContain('Intermediate'); // key translated
    expect(text()).toContain('overall 70%');
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelectorAll('.bucket').length).toBe(5);
    expect(el.querySelectorAll('.bucket.thin').length).toBe(4);
  });

  it('draws the strengths radar and switches the grouping', async () => {
    http.expectOne('/api/progress').flush(PROGRESS);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    const tab = (label: string) =>
      Array.from(el.querySelectorAll<HTMLButtonElement>('button.tab')).find((b) =>
        (b.textContent ?? '').includes(label),
      )!;

    expect(text()).toContain('Strengths by group');
    // only one category has answers, so there is nothing to draw yet
    expect(el.querySelector('app-radar-chart svg')).toBeNull();
    expect(text()).toContain('at least three different groups');

    tab('Difficulty').click();
    await fixture.whenStable();
    expect(el.querySelector('app-radar-chart svg')).toBeTruthy();
    expect(el.querySelectorAll('app-radar-chart .axis-name').length).toBe(3);
    expect(el.querySelector('app-radar-chart')!.textContent).toContain('70% right · 20 answers');
    expect(tab('Difficulty').getAttribute('aria-selected')).toBe('true');
  });

  it('invites a new player to train', async () => {
    http.expectOne('/api/progress').flush({
      ...PROGRESS,
      totals: { ...PROGRESS.totals, evaluatedPositions: 0 },
    });
    await fixture.whenStable();
    expect(text()).toContain('No evaluations yet');
  });

  it('reports a load error', async () => {
    http.expectOne('/api/progress').flush(null, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();
    expect(text()).toContain('Could not load your progress.');
  });
});
