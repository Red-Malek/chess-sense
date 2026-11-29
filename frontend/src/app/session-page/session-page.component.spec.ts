import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component, input } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { BoardViewComponent } from '../board-view/board-view.component';
import { SessionService } from '../services/session.service';
import { SessionPageComponent } from './session-page.component';

/** Stands in for the real board so the tests do not need to render SVG. */
@Component({ selector: 'app-board-view', template: '' })
class BoardStubComponent {
  readonly fen = input.required<string>();
  readonly interactive = input(false);
  readonly tryMove = input<(from: string, to: string) => boolean>(() => false);
}

const START = 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1';
const SECOND = '8/8/8/8/8/5k2/8/K1N5 w - - 0 1';

describe('SessionPageComponent', () => {
  let fixture: ComponentFixture<SessionPageComponent>;
  let session: SessionService;

  const el = () => fixture.nativeElement as HTMLElement;
  const text = () => el().textContent ?? '';
  const board = () =>
    fixture.debugElement.query(By.directive(BoardStubComponent))
      .componentInstance as BoardStubComponent;
  const button = (label: string) =>
    Array.from(el().querySelectorAll('button')).find((b) =>
      (b.textContent ?? '').includes(label),
    ) as HTMLButtonElement;

  /** Chooses "White is better" at 80% and presses "Lock answer". */
  async function lockAnswer() {
    el().querySelectorAll<HTMLInputElement>('input[type="radio"]')[0].click();
    const range = el().querySelector<HTMLInputElement>('input[type="range"]')!;
    range.value = '80';
    range.dispatchEvent(new Event('input'));
    range.click();
    await fixture.whenStable();
    button('Lock answer').click();
    await fixture.whenStable();
  }

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [SessionPageComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    })
      .overrideComponent(SessionPageComponent, {
        remove: { imports: [BoardViewComponent] },
        add: { imports: [BoardStubComponent] },
      })
      .compileComponents();
    fixture = TestBed.createComponent(SessionPageComponent);
    session = TestBed.inject(SessionService);
    TestBed.inject(HttpTestingController)
      .expectOne('data/positions.json')
      .flush([
        { id: 1, fen: START },
        { id: 2, fen: SECOND },
      ]);
    await fixture.whenStable();
  });

  it('starts by asking for an evaluation of the first position', () => {
    expect(board().fen()).toBe(START);
    expect(board().interactive()).toBe(false);
    expect(text()).toContain('Evaluate this position');
    expect(text()).toContain('Position 1 of 2');
    expect(button('Lock answer')).toBeTruthy();
    expect(button('Previous').disabled).toBe(true);
    expect(button('Next').disabled).toBe(true);
  });

  it('locking the answer unlocks the board without recording anything yet', async () => {
    await lockAnswer();
    expect(text()).toContain('Now prove it');
    expect(text()).toContain('White is better');
    expect(text()).toContain('80%');
    expect(board().interactive()).toBe(true);
    expect(session.answerCount()).toBe(0);
    expect(button('Submit evaluation').disabled).toBe(true);
    expect(button('Next').disabled).toBe(true);
  });

  it('accepts legal moves, rejects illegal ones and lists the line', async () => {
    await lockAnswer();
    expect(board().tryMove()('a1', 'a5')).toBe(false);
    expect(board().tryMove()('e2', 'e4')).toBe(true);
    await fixture.whenStable();
    expect(board().fen()).toContain('4P3');
    expect(text()).toContain('e4');
    expect(button('Submit evaluation').disabled).toBe(false);
  });

  it('submits the answer together with the line and allows moving on', async () => {
    await lockAnswer();
    board().tryMove()('e2', 'e4');
    await fixture.whenStable();
    button('Submit evaluation').click();
    await fixture.whenStable();

    expect(text()).toContain('Evaluation recorded');
    expect(board().interactive()).toBe(false);
    expect(session.answerCount()).toBe(1);
    expect(session.lineFor(1)?.moves.map((m) => m.san)).toEqual(['e4']);
    expect(session.lineFor(1)?.startFen).toBe(START);

    button('Next').click();
    await fixture.whenStable();
    expect(text()).toContain('Position 2 of 2');
    expect(text()).toContain('Evaluate this position');
    expect(board().fen()).toBe(SECOND);
  });

  it('records the answer without a line when the proof is skipped', async () => {
    await lockAnswer();
    button('Skip proof').click();
    await fixture.whenStable();
    expect(session.answerCount()).toBe(1);
    expect(session.lineFor(1)).toBeUndefined();
    expect(text()).toContain('No line was entered for this position.');
  });

  it('undo and reset take moves back', async () => {
    await lockAnswer();
    board().tryMove()('e2', 'e4');
    board().tryMove()('e7', 'e5');
    await fixture.whenStable();
    button('Undo').click();
    await fixture.whenStable();
    expect(board().fen()).toContain('4P3');
    expect(board().fen()).not.toContain('4p3');
    button('Reset').click();
    await fixture.whenStable();
    expect(board().fen().split(' ')[0]).toBe(START.split(' ')[0]);
    expect(button('Submit evaluation').disabled).toBe(true);
  });
});
