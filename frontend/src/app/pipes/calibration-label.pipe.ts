import { Pipe, PipeTransform } from '@angular/core';
import { CalibrationLabel } from '../models/progress.model';

const LABELS: Record<CalibrationLabel, string> = {
  OVERCONFIDENT: 'Overconfident',
  UNDERCONFIDENT: 'Underconfident',
  WELL_CALIBRATED: 'Well calibrated',
  INSUFFICIENT_DATA: 'Not enough data',
};

@Pipe({ name: 'calibrationLabel' })
export class CalibrationLabelPipe implements PipeTransform {
  transform(label: CalibrationLabel | null | undefined): string {
    return label ? (LABELS[label] ?? String(label)) : '';
  }
}
