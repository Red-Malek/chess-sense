import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ClockPipe } from '../pipes/clock.pipe';
import { LineStatusLabelPipe } from '../pipes/line-status-label.pipe';
import { VerdictLabelPipe } from '../pipes/verdict-label.pipe';
import { TrainingSessionService } from '../services/training-session.service';
import { describeConfiguration } from '../history-page/session-configuration';
import { summarize } from './results-summary';

@Component({
  selector: 'app-results-page',
  imports: [RouterLink, VerdictLabelPipe, ClockPipe, LineStatusLabelPipe],
  styleUrl: './results-page.component.css',
  templateUrl: './results-page.component.html',
})
export class ResultsPageComponent {
  protected readonly training = inject(TrainingSessionService);
  private readonly route = inject(ActivatedRoute);

  protected readonly invalidId = signal(false);
  protected readonly describe = describeConfiguration;

  protected readonly summary = computed(() =>
    summarize(this.training.resultList(), this.training.total()),
  );

  protected readonly calibrationText = computed(() => {
    const s = this.summary();
    switch (s.calibration) {
      case 'overconfident':
        return `You were more confident (${s.averageConfidence}%) than accurate (${s.accuracy}%).`;
      case 'underconfident':
        return `You were more accurate (${s.accuracy}%) than confident (${s.averageConfidence}%).`;
      case 'well-calibrated':
        return 'Your confidence matched your accuracy well.';
      default:
        return null;
    }
  });

  constructor() {
    this.route.paramMap.pipe(takeUntilDestroyed()).subscribe((params) => {
      const id = Number(params.get('id'));
      if (Number.isInteger(id) && id > 0) {
        this.invalidId.set(false);
        this.training.open(id, false);
      } else {
        this.invalidId.set(true);
      }
    });
  }
}
