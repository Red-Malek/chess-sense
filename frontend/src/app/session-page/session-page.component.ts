import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { BoardViewComponent } from '../board-view/board-view.component';
import { Answer } from '../models/answer.model';
import { ChessPosition } from '../models/chess-position.model';
import { MoveListComponent } from '../move-list/move-list.component';
import { ClockPipe } from '../pipes/clock.pipe';
import { PositionService } from '../services/position.service';
import { SessionService } from '../services/session.service';
import { VerdictFormComponent } from '../verdict-form/verdict-form.component';
import { CalculationLine, moveNumberInfo } from './calculation-line';

/** evaluating: choose a verdict; proving: enter a line; submitted: recorded, read-only. */
type Stage = 'evaluating' | 'proving' | 'submitted';

const VERDICT_LABELS: Record<string, string> = {
  WHITE_BETTER: 'White is better',
  EQUAL: 'Equal',
  BLACK_BETTER: 'Black is better',
};

@Component({
  imports: [BoardViewComponent, VerdictFormComponent, MoveListComponent, ClockPipe],
  selector: 'app-session-page',
  styleUrl: './session-page.component.css',
  templateUrl: './session-page.component.html',
})
export class SessionPageComponent {
  protected readonly positionService = inject(PositionService);
  private readonly sessionService = inject(SessionService);

  protected readonly currentIndex = signal(0);
  protected readonly currentPosition = computed<ChessPosition | undefined>(
    () => this.positionService.positions()[this.currentIndex()],
  );

  /** The answer locked in for the current position, before it is submitted. */
  private readonly lockedAnswer = signal<Answer | null>(null);
  private readonly line = signal<CalculationLine | null>(null);

  private readonly savedAnswer = computed(() =>
    this.sessionService.answers().find((a) => a.positionId === this.currentPosition()?.id),
  );
  private readonly savedLine = computed(() => {
    const position = this.currentPosition();
    return position ? this.sessionService.lineFor(position.id) : undefined;
  });

  protected readonly stage = computed<Stage>(() =>
    this.savedAnswer() ? 'submitted' : this.lockedAnswer() ? 'proving' : 'evaluating',
  );
  protected readonly shownAnswer = computed(() => this.savedAnswer() ?? this.lockedAnswer());

  protected readonly prompt = computed(() => {
    switch (this.stage()) {
      case 'evaluating':
        return 'Evaluate this position';
      case 'proving':
        return 'Now prove it: play your line';
      default:
        return 'Evaluation recorded';
    }
  });

  /** The moves currently shown: the live line while proving, the stored one afterwards. */
  protected readonly lineMoves = computed(() =>
    this.stage() === 'proving' ? (this.line()?.moves() ?? []) : (this.savedLine()?.moves ?? []),
  );
  protected readonly sans = computed(() => this.lineMoves().map((m) => m.san));
  protected readonly numbering = computed(() => {
    const position = this.currentPosition();
    return moveNumberInfo(position?.fen ?? '');
  });

  protected readonly boardFen = computed(() => {
    const position = this.currentPosition();
    if (!position) return '';
    if (this.stage() === 'proving') return this.line()?.fen() ?? position.fen;
    const moves = this.stage() === 'submitted' ? (this.savedLine()?.moves ?? []) : [];
    return moves.length ? moves[moves.length - 1].fenAfter : position.fen;
  });

  protected readonly canGoPrevious = computed(
    () => this.currentIndex() > 0 && this.stage() !== 'proving',
  );
  protected readonly canGoNext = computed(
    () =>
      this.stage() === 'submitted' &&
      this.currentIndex() < this.positionService.positions().length - 1,
  );

  protected readonly elapsed = signal(0);
  protected readonly timeShown = computed(() => {
    const position = this.currentPosition();
    const saved = position && this.stage() === 'submitted'
      ? this.sessionService.secondsFor(position.id)
      : undefined;
    return saved ?? this.elapsed();
  });

  constructor() {
    this.positionService.load();
    const timer = setInterval(() => {
      if (this.stage() !== 'submitted' && this.currentPosition()) {
        this.elapsed.update((s) => s + 1);
      }
    }, 1000);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }

  /** Passed to the board: plays the move on the line if it is legal. */
  protected readonly tryMove = (from: string, to: string): boolean =>
    this.line()?.tryMove(from, to) ?? false;

  protected verdictLabel(answer: Answer): string {
    return VERDICT_LABELS[answer.verdict] ?? String(answer.verdict);
  }

  protected lock(answer: Answer, position: ChessPosition): void {
    this.lockedAnswer.set(answer);
    this.line.set(new CalculationLine(position.fen));
  }

  protected undo(): void {
    this.line()?.undo();
  }

  protected reset(): void {
    this.line()?.reset();
  }

  protected submit(withLine: boolean): void {
    const answer = this.lockedAnswer();
    const position = this.currentPosition();
    if (!answer || !position) return;
    const moves = withLine ? (this.line()?.moves() ?? []) : [];
    this.sessionService.submitAnswer(answer, {
      line: moves.length ? { startFen: position.fen, moves: [...moves] } : undefined,
      seconds: this.elapsed(),
    });
    this.lockedAnswer.set(null);
    this.line.set(null);
  }

  protected go(step: -1 | 1): void {
    const last = this.positionService.positions().length - 1;
    this.currentIndex.update((i) => Math.min(Math.max(i + step, 0), last));
    this.lockedAnswer.set(null);
    this.line.set(null);
    this.elapsed.set(0);
  }
}
