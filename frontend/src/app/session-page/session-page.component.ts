import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { BoardViewComponent } from '../board-view/board-view.component';
import { Answer } from '../models/answer.model';
import { SessionPositionView } from '../models/session.model';
import { Verdict } from '../models/verdict.model';
import { MoveListComponent } from '../move-list/move-list.component';
import { ClockPipe } from '../pipes/clock.pipe';
import { ReferenceLinesComponent } from '../reference-lines/reference-lines.component';
import { VerdictLabelPipe } from '../pipes/verdict-label.pipe';
import { TrainingSessionService } from '../services/training-session.service';
import { VerdictFormComponent } from '../verdict-form/verdict-form.component';
import { CalculationLine, fenAfterUci, moveNumberInfo } from './calculation-line';
import { sideToMove } from './side-to-move';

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
    ReferenceLinesComponent,
    ClockPipe,
    VerdictLabelPipe,
    RouterLink,
  ],
  selector: 'app-session-page',
  host: { '(document:keydown.escape)': 'keepPlaying()' },
  styleUrl: './session-page.component.css',
  templateUrl: './session-page.component.html',
})
export class SessionPageComponent {
  protected readonly training = inject(TrainingSessionService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  protected readonly invalidId = signal(false);

  /** The answer locked in for the current position, before it is submitted. */
  private readonly lockedAnswer = signal<Answer | null>(null);
  private readonly line = signal<CalculationLine | null>(null);

  /** The line the server stored with the accepted answer (empty when none was submitted). */
  private readonly savedLine = computed(() => this.training.currentResult()?.submittedLine ?? []);

  /** Reference line previewed on the board after submission, or null for the player's line. */
  protected readonly previewIndex = signal<number | null>(null);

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

  /** SAN of the moves shown: the live line while proving, the stored one afterwards. */
  protected readonly sans = computed(() =>
    this.stage() === 'proving'
      ? (this.line()?.moves() ?? []).map((m) => m.san)
      : this.savedLine().map((m) => m.san),
  );
  protected readonly lineLength = computed(() => this.sans().length);
  protected readonly numbering = computed(() =>
    moveNumberInfo(this.training.current()?.position.fen ?? ''),
  );

  protected readonly boardFen = computed(() => {
    const view = this.training.current();
    if (!view) return '';
    if (this.stage() === 'proving') return this.line()?.fen() ?? view.position.fen;
    if (this.stage() !== 'submitted') return view.position.fen;
    const preview = this.previewIndex();
    const reference = this.training.currentResult()?.referenceLines.find((l) => l.index === preview);
    if (reference) {
      return fenAfterUci(view.position.fen, reference.moves.map((m) => m.uci));
    }
    const moves = this.savedLine();
    return moves.length ? (moves[moves.length - 1].fenAfter ?? view.position.fen) : view.position.fen;
  });

  /** Whose turn it is in the position as given (not in the line the player is entering). */
  protected readonly turn = computed(() => sideToMove(this.training.current()?.position.fen ?? ''));

  /** The "end this session?" confirmation is open. */
  protected readonly leaving = signal(false);
  protected readonly ending = signal(false);
  protected readonly endError = signal<string | null>(null);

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
    this.previewIndex.set(null);
    this.training.submit(view, answer, {
      line: moves.length ? { startFen: view.position.fen, moves: [...moves] } : undefined,
      seconds: this.elapsed(),
    });
  }

  /** Back arrow: an unfinished session asks first; a finished one just goes back to the list. */
  protected back(): void {
    if (this.training.session()?.status === 'IN_PROGRESS') {
      this.leaving.set(true);
    } else {
      void this.router.navigateByUrl('/history');
    }
  }

  protected keepPlaying(): void {
    this.leaving.set(false);
    this.endError.set(null);
  }

  /** Ends the session on the server (answers are kept), then returns to the setup page. */
  protected endSession(): void {
    const session = this.training.session();
    if (!session || this.ending()) return;
    this.ending.set(true);
    this.endError.set(null);
    this.training.abandon(session.id).subscribe({
      next: () => {
        this.ending.set(false);
        this.leaving.set(false);
        void this.router.navigateByUrl('/setup');
      },
      error: () => {
        this.ending.set(false);
        this.endError.set('Could not end the session. Try again.');
      },
    });
  }

  protected go(step: -1 | 1): void {
    this.resetLocal();
    this.training.go(step);
  }

  private resetLocal(): void {
    this.previewIndex.set(null);
    this.lockedAnswer.set(null);
    this.line.set(null);
    this.elapsed.set(0);
    this.leaving.set(false);
    this.ending.set(false);
    this.endError.set(null);
  }
}
