import { Injectable, computed, signal } from '@angular/core';
import { Answer } from '../models/answer.model';
import { SubmittedLine } from '../models/submitted-line.model';

/** Optional extras stored with an answer. */
export interface AnswerExtras {
  line?: SubmittedLine;
  seconds?: number;
}

@Injectable({ providedIn: 'root' })
export class SessionService {
  private readonly _answers = signal<Answer[]>([]);
  private readonly _extras = signal<Record<number, AnswerExtras>>({});

  readonly answers = this._answers.asReadonly();
  readonly answerCount = computed(() => this._answers().length);

  submitAnswer(answer: Answer, extras: AnswerExtras = {}): void {
    this._answers.update((answers) => [...answers, answer]);
    this._extras.update((all) => ({ ...all, [answer.positionId]: extras }));
  }

  lineFor(positionId: number): SubmittedLine | undefined {
    return this._extras()[positionId]?.line;
  }

  secondsFor(positionId: number): number | undefined {
    return this._extras()[positionId]?.seconds;
  }
}
