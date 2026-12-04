import { Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ProgressTotals } from '../models/progress.model';
import { CalibrationLabelPipe } from '../pipes/calibration-label.pipe';

/** Small summary card on the home page. The numbers come from GET /api/progress via the parent. */
@Component({
  imports: [RouterLink, CalibrationLabelPipe],
  selector: 'app-progress-preview',
  templateUrl: './progress-preview.component.html',
  styleUrl: './progress-preview.component.css',
})
export class ProgressPreviewComponent {
  readonly loggedIn = input(false);
  readonly totals = input<ProgressTotals | null>(null);

  protected readonly hasData = computed(
    () => this.loggedIn() && (this.totals()?.evaluatedPositions ?? 0) > 0,
  );
}
