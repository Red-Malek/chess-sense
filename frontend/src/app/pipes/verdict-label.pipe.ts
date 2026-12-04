import { Pipe, PipeTransform } from '@angular/core';
import { Verdict } from '../models/verdict.model';

const LABELS: Record<Verdict, string> = {
  WHITE_BETTER: 'White is better',
  EQUAL: 'Equal',
  BLACK_BETTER: 'Black is better',
};

/** Turns a verdict code such as WHITE_BETTER into its readable label. */
@Pipe({ name: 'verdictLabel' })
export class VerdictLabelPipe implements PipeTransform {
  transform(verdict: Verdict | null | undefined): string {
    return verdict ? (LABELS[verdict] ?? String(verdict)) : '';
  }
}
