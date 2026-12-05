import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { SessionSummary } from '../models/session.model';
import { HistoryPageComponent } from './history-page.component';

const session = (over: Partial<SessionSummary>): SessionSummary => ({
  id: 1,
  status: 'IN_PROGRESS',
  requestedPositionCount: 5,
  positionCount: 5,
  answeredCount: 3,
  createdAt: '2026-01-01T10:00:00Z',
  completedAt: null,
  configuration: { categories: [], difficulty: null, gamePhase: null },
  ...over,
});

describe('HistoryPageComponent', () => {
  async function create(sessions: SessionSummary[]) {
    await TestBed.configureTestingModule({
      imports: [HistoryPageComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();
    const fixture = TestBed.createComponent(HistoryPageComponent);
    TestBed.inject(HttpTestingController).expectOne('/api/sessions').flush(sessions);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('lists sessions with progress and the right link for each state', async () => {
    const el = await create([
      session({ id: 2, status: 'COMPLETED', answeredCount: 5, completedAt: '2026-01-01T10:10:00Z' }),
      session({ id: 1 }),
    ]);

    const text = el.textContent ?? '';
    expect(text).toContain('5 / 5 answered');
    expect(text).toContain('3 / 5 answered');
    expect(text).toContain('Completed');
    expect(text).toContain('In progress');
    expect(text).toContain('All categories · All levels · All phases');
    expect(el.querySelector('a[href="/session/2/results"]')).toBeTruthy();
    expect(el.querySelector('a[href="/session/1"]')).toBeTruthy();
  });

  it('marks ended sessions and links to their results only when something was answered', async () => {
    const el = await create([
      session({ id: 4, status: 'ABANDONED', answeredCount: 2 }),
      session({ id: 3, status: 'ABANDONED', answeredCount: 0 }),
    ]);

    expect(el.textContent).toContain('Ended early');
    expect(el.querySelector('a[href="/session/4/results"]')).toBeTruthy();
    expect(el.querySelector('a[href="/session/3/results"]')).toBeNull();
    expect(el.querySelector('a[href="/session/3"]')).toBeNull(); // no "Continue" for an ended session
  });

  it('invites the player to start a session when there are none', async () => {
    const el = await create([]);
    expect(el.textContent).toContain('No sessions yet');
  });
});
