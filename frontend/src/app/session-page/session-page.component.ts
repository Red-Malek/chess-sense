import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { BoardViewComponent } from '../board-view/board-view.component';
import { Answer } from '../models/answer.model';
import { SessionPositionView } from '../models/session.model';
import { Verdict } from '../models/verdict.model';
import { MoveListComponent } from '../move-list/move-list.component';
import { ClockPipe } from '../pipes/clock.pipe';
import { VerdictLabelPipe } from '../pipes/verdict-label.pipe';
import { TrainingSessionService } from '../services/training-session.service';
import { VerdictFormComponent } from '../verdict-form/verdict-form.component';
import { CalculationLine, moveNumberInfo } from './calculation-line';

/** evaluating: choose a verdict; proving: enter a line; submitted: recorded, reference shown. */
type Stage = 'evaluating' | 'proving' | 'submitted';

interface ShownAnswer {
  verdict: Verdict;
  confidence: number;
}

@Component({
  imports: [
    BoardViewComponent,
    VerdictFormComponent,
    MoveListComponent,
    ClockPipe,
    VerdictLabelPipe,
    RouterLink,
  ],
  selector: 'app-session-page',
  styleUrl: './session-page.component.css',
  templateUrl: './session-page.component.html',
})
export class SessionPageComponent {
  protected readonly training = inject(TrainingSessionService);
  private readonly route = inject(ActivatedRoute);

  protected readonly invalidId = signal(false);

  /** The answer locked in for the current position, before it is submitted. */
  private readonly lockedAnswer = signal<Answer | null>(null);
  private readonly line = signal<CalculationLine | null>(null);

  private readonly savedLine = computed(() => this.training.lines()[this.training.currentIndex()]);

  protected readonly stage = computed<Stage>(() =>
    this.training.currentResult() ? 'submitted' : this.lockedAnswer() ? 'proving' : 'evaluating',
  );

  protected readonly shownAnswer = computed<ShownAnswer | null>(() => {
    const result = this.training.currentResult();
    if (result) return { verdict: result.userVerdict, confidence: result.confidence };
    return this.lockedAnswer();
  });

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
  protected readonly numbering = computed(() =>
    moveNumberInfo(this.training.current()?.position.fen ?? ''),
  );

  protected readonly boardFen = computed(() => {
    const view = this.training.current();
    if (!view) return '';
    if (this.stage() === 'proving') return this.line()?.fen() ?? view.position.fen;
    const moves = this.stage() === 'submitted' ? (this.savedLine()?.moves ?? []) : [];
    return moves.length ? moves[moves.length - 1].fenAfter : view.position.fen;
  });

  protected readonly canGoPrevious = computed(
    () => this.training.currentIndex() > 0 && this.stage() !== 'proving',
  );
  protected readonly canGoNext = computed(
    () =>
      this.stage() === 'submitted' && this.training.currentIndex() < this.training.total() - 1,
  );

  protected readonly elapsed = signal(0);
  protected readonly timeShown = computed(() => {
    const result = this.training.currentResult();
    return result?.secondsSpent ?? this.elapsed();
  });

  constructor() {
    this.route.paramMap.pipe(takeUntilDestroyed()).subscribe((params) => {
      const id = Number(params.get('id'));
      this.resetLocal();
      if (Number.isInteger(id) && id > 0) {
        this.invalidId.set(false);
        this.training.open(id);
      } else {
        this.invalidId.set(true);
      }
    });

    const timer = setInterval(() => {
      if (this.stage() !== 'submitted' && this.training.current()) {
        this.elapsed.update((s) => s + 1);
      }
    }, 1000);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }

  /** Passed to the board: plays the move on the line if it is legal. */
  protected readonly tryMove = (from: string, to: string): boolean =>
    this.line()?.tryMove(from, to) ?? false;

  /**
   * The verdict form emits an Answer whose positionId is the session position id
   * (it is bound to view.sessionPositionId in the template).
   */
  protected lock(answer: Answer, view: SessionPositionView): void {
    this.lockedAnswer.set(answer);
    this.line.set(new CalculationLine(view.position.fen));
  }

  protected undo(): void {
    this.line()?.undo();
  }

  protected reset(): void {
    this.line()?.reset();
  }

  protected submit(withLine: boolean): void {
    const answer = this.lockedAnswer();
    const view = this.training.current();
    if (!answer || !view || this.training.submitting()) return;
    const moves = withLine ? (this.line()?.moves() ?? []) : [];
    this.training.submit(view, answer, {
      line: moves.length ? { startFen: view.position.fen, moves: [...moves] } : undefined,
      seconds: this.elapsed(),
    });
  }

  protected go(step: -1 | 1): void {
    this.resetLocal();
    this.training.go(step);
  }

  private resetLocal(): void {
    this.lockedAnswer.set(null);
    this.line.set(null);
    this.elapsed.set(0);
  }
}
