import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthStateService } from '../auth/auth-state.service';
import { signal } from '@angular/core';
import { ProgressTotals } from '../models/progress.model';
import { ProgressService } from '../services/progress.service';
import { HomePageComponent } from './home-page.component';

describe('HomePageComponent', () => {
  let fixture: ComponentFixture<HomePageComponent>;
  const text = () => (fixture.nativeElement as HTMLElement).textContent ?? '';

  const progress = signal<{ totals: ProgressTotals } | null>(null);
  const load = vi.fn();

  async function create(loggedIn: boolean) {
    progress.set(null);
    load.mockReset();
    await TestBed.configureTestingModule({
      imports: [HomePageComponent],
      providers: [
        provideRouter([]),
        { provide: AuthStateService, useValue: { loggedIn: () => loggedIn } },
        { provide: ProgressService, useValue: { progress, load } },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(HomePageComponent);
    await fixture.whenStable();
  }

  it('offers account creation and Sign In when logged out', async () => {
    await create(false);
    expect(text()).toContain('Create an account');
    expect(text()).toContain('Sign In');
    expect(text()).toContain('Solve positions to see your stats');
  });

  it('offers Start Training and View Progress when logged in', async () => {
    await create(true);
    expect(text()).toContain('View Progress');
    expect(text()).not.toContain('Create an account');
  });

  it('loads and shows server stats only when logged in', async () => {
    await create(true);
    expect(load).toHaveBeenCalled();
    progress.set({
      totals: {
        completedSessions: 2,
        inProgressSessions: 0,
        evaluatedPositions: 12,
        correct: 9,
        accuracy: 75,
        averageConfidence: 82.5,
        calibrationGap: 7.5,
        calibrationLabel: 'OVERCONFIDENT',
        brierScore: 0.3,
        linesSubmitted: 4,
        linesAccepted: 2,
        lineAcceptanceRate: 50,
        averageSecondsSpent: 40,
      },
    });
    await fixture.whenStable();
    expect(text()).toContain('75%');
    expect(text()).toContain('82.5%');
    expect(text()).toContain('+7.5');
    expect(text()).toContain('Overconfident');
    expect(text()).not.toContain('Solve positions to see your stats');
  });

  it('does not load stats when logged out', async () => {
    await create(false);
    expect(load).not.toHaveBeenCalled();
  });

  it('lists the three how-it-works steps and three features', async () => {
    await create(false);
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelectorAll('.how-step').length).toBe(3);
    expect(el.querySelectorAll('.feature').length).toBe(3);
  });
});
