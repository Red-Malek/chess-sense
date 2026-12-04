import { Component, input } from '@angular/core';
import { ProgressBreakdown } from '../../models/progress.model';
import { CalibrationLabelPipe } from '../../pipes/calibration-label.pipe';

/** Accuracy, confidence and line acceptance per category, difficulty or game phase. */
@Component({
  selector: 'app-breakdown-table',
  imports: [CalibrationLabelPipe],
  templateUrl: './breakdown-table.component.html',
  styleUrl: './breakdown-table.component.css',
})
export class BreakdownTableComponent {
  readonly heading = input.required<string>();
  readonly rows = input.required<readonly ProgressBreakdown[]>();
  /** Optional readable names for keys such as INTERMEDIATE. */
  readonly labels = input<Record<string, string>>({});
}
