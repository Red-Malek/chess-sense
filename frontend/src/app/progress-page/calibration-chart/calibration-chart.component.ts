import { Component, input } from '@angular/core';
import { CalibrationBucket } from '../../models/progress.model';
import { CalibrationLabelPipe } from '../../pipes/calibration-label.pipe';

/**
 * For each confidence bucket: the confidence the player actually stated (average) next to how
 * often they were actually right. Equal bars mean good calibration.
 */
@Component({
  selector: 'app-calibration-chart',
  imports: [CalibrationLabelPipe],
  templateUrl: './calibration-chart.component.html',
  styleUrl: './calibration-chart.component.css',
})
export class CalibrationChartComponent {
  readonly buckets = input.required<readonly CalibrationBucket[]>();
  readonly minimumPerGroup = input(5);
}
