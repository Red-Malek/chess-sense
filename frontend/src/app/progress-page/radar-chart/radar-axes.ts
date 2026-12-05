import { ProgressBreakdown } from '../../models/progress.model';

/** One spoke of the radar chart. Percentages are 0-100; null means nothing answered yet. */
export interface RadarAxis {
  label: string;
  accuracy: number | null;
  confidence: number | null;
  count: number;
}

/**
 * Turns the backend breakdown rows into radar axes.
 * With `order`, exactly those keys are drawn in that order (a missing key becomes an empty axis),
 * so a fixed set such as the three game phases always keeps its shape.
 * Without it, the keys that exist are drawn alphabetically.
 */
export function toRadarAxes(
  rows: readonly ProgressBreakdown[],
  labels: Record<string, string> = {},
  order?: readonly string[],
): RadarAxis[] {
  const byKey = new Map(rows.map((r) => [r.key, r]));
  const keys = order ? [...order] : rows.map((r) => r.key).sort((a, b) => a.localeCompare(b));
  return keys.map((key) => {
    const row = byKey.get(key);
    return {
      label: labels[key] ?? key,
      accuracy: row?.accuracy ?? null,
      confidence: row?.averageConfidence ?? null,
      count: row?.count ?? 0,
    };
  });
}
