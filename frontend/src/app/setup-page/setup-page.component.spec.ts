import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { SetupPageComponent } from './setup-page.component';

const DIFFICULTIES = ['EASY', 'INTERMEDIATE', 'ADVANCED'];
const PHASES = ['OPENING', 'MIDDLEGAME', 'ENDGAME'];
const CATEGORY_NAMES = ['Tactical', 'Positional', 'Defensive', 'Technical'];

/** Positions spread evenly over difficulty, phase and category, as the API would serve them. */
function makePositions(count: number) {
  return Array.from({ length: count }, (_, i) => ({
    id: i + 1,
    fen: 'x',
    difficulty: DIFFICULTIES[i % 3],
    gamePhase: PHASES[Math.floor(i / 3) % 3],
    categories: [{ id: (i % 4) + 1, name: CATEGORY_NAMES[i % 4], description: null }],
  }));
}

const CREATED = {
  id: 42,
  status: 'IN_PROGRESS',
  requestedPositionCount: 5,
  positionCount: 5,
  answeredCount: 0,
  createdAt: '2026-01-01T10:00:00Z',
  completedAt: null,
};

describe('SetupPageComponent', () => {
  let fixture: ComponentFixture<SetupPageComponent>;
  let http: HttpTestingController;
  let navigate: ReturnType<typeof vi.fn>;

  const el = () => fixture.nativeElement as HTMLElement;
  const text = () => el().textContent ?? '';
  const inputs = (name: string) =>
    Array.from(el().querySelectorAll<HTMLInputElement>(`input[name="${name}"]`));
  const start = () => el().querySelector<HTMLButtonElement>('.start');

  async function setup(positionCount: number) {
    navigate = vi.fn().mockResolvedValue(true);
    await TestBed.configureTestingModule({
      imports: [SetupPageComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: Router, useValue: { navigate } },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(SetupPageComponent);
    http = TestBed.inject(HttpTestingController);
    http.expectOne('/api/positions').flush(makePositions(positionCount));
    await fixture.whenStable();
  }

  it('starts with all categories, All filters and 10 positions', async () => {
    await setup(30);
    const boxes = el().querySelectorAll<HTMLInputElement>('input[type="checkbox"]');
    expect(Array.from(boxes).every((b) => b.checked)).toBe(true);
    expect(inputs('difficulty').find((r) => r.checked)?.value).toBe('ALL');
    expect(inputs('phase').find((r) => r.checked)?.value).toBe('ALL');
    expect(inputs('length').find((r) => r.checked)?.value).toBe('10');
  });

  it('keeps at least one category selected', async () => {
    await setup(30);
    const boxes = Array.from(el().querySelectorAll<HTMLInputElement>('input[type="checkbox"]'));
    for (const box of boxes) {
      box.click();
      fixture.detectChanges();
    }
    expect(boxes.filter((b) => b.checked).length).toBe(1);
  });

  it('disables lengths larger than the pool and falls back to the largest available', async () => {
    await setup(12);
    expect(inputs('length').map((r) => r.disabled)).toEqual([false, false, true, true]);
    inputs('length')[1].click();
    fixture.detectChanges();
    expect(text()).toContain('10 positions');
  });

  it('uses the whole pool when it is smaller than every preset', async () => {
    await setup(3);
    expect(inputs('length').every((r) => r.disabled)).toBe(true);
    expect(text()).toContain('3 positions');
    expect(start()?.disabled).toBe(false);
  });

  it('blocks Start when nothing matches', async () => {
    await setup(0);
    expect(start()?.disabled).toBe(true);
    expect(text()).toContain('No positions match these filters.');
  });

  it('shows the real number of positions matching the difficulty filter', async () => {
    await setup(30);
    inputs('difficulty')[1].click(); // Easy: every third position
    fixture.detectChanges();
    expect(text()).toContain('10 matching positions available');
  });

  it('narrows the count when a category is switched off', async () => {
    await setup(12); // three positions per category
    el().querySelectorAll<HTMLInputElement>('input[type="checkbox"]')[1].click(); // Positional
    fixture.detectChanges();
    expect(text()).toContain('9 matching positions available');
  });

  it('creates the session on the server and opens it', async () => {
    await setup(30);
    inputs('difficulty')[2].click(); // Intermediate
    inputs('length')[0].click(); // 5
    fixture.detectChanges();
    start()?.click();

    const req = http.expectOne('/api/sessions');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ count: 5, difficulty: 'INTERMEDIATE' });
    req.flush(CREATED);

    expect(navigate).toHaveBeenCalledWith(['/session', 42]);
  });

  it('sends the ids of the selected categories only when some are switched off', async () => {
    await setup(12);
    el().querySelectorAll<HTMLInputElement>('input[type="checkbox"]')[1].click(); // Positional off
    fixture.detectChanges();
    start()?.click();

    const req = http.expectOne('/api/sessions');
    expect(req.request.body.categoryIds).toEqual([1, 3, 4]);
    req.flush(CREATED);
  });

  it('shows the server message and stays on the page when the session cannot be created', async () => {
    await setup(30);
    start()?.click();
    http
      .expectOne('/api/sessions')
      .flush(
        { title: 'Bad request', detail: 'Requested 10 positions but only 3 match the selected filters' },
        { status: 400, statusText: 'Bad Request' },
      );
    await fixture.whenStable();

    expect(text()).toContain('only 3 match');
    expect(navigate).not.toHaveBeenCalled();
    expect(start()?.disabled).toBe(false);
  });
});
