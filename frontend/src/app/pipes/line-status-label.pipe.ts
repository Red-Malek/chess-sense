import { Pipe, PipeTransform } from '@angular/core';
import { LineStatus } from '../models/session.model';

const LABELS: Record<LineStatus, string> = {
  ACCEPTED: 'Accepted',
  NOT_ACCEPTED: 'Not accepted',
  NOT_SUBMITTED: 'No line',
};

/** Turns a line status such as NOT_ACCEPTED into its readable label. */
@Pipe({ name: 'lineStatusLabel' })
export class LineStatusLabelPipe implements PipeTransform {
  transform(status: LineStatus | null | undefined): string {
    return status ? (LABELS[status] ?? String(status)) : '';
  }
}
