import { Component, computed, input } from '@angular/core';
import { RadarAxis } from './radar-axes';

const WIDTH = 440;
const HEIGHT = 380;
const CX = WIDTH / 2;
const CY = 190;
const RADIUS = 120;
const LABEL_GAP = 16;
const RINGS = [25, 50, 75, 100];

interface Point {
  x: number;
  y: number;
}

const polar = (index: number, total: number, percent: number, radius = RADIUS): Point => {
  const angle = -Math.PI / 2 + (2 * Math.PI * index) / total;
  const r = (radius * percent) / 100;
  return { x: CX + r * Math.cos(angle), y: CY + r * Math.sin(angle) };
};

const toPoints = (points: Point[]): string =>
  points.map((p) => `${p.x.toFixed(1)},${p.y.toFixed(1)}`).join(' ');

/**
 * Radar chart with one spoke per group: how often the player was right (solid) next to the
 * confidence they stated (dashed). A spoke with no answers stays at the centre and is drawn
 * without a dot. Needs at least three groups to form a shape.
 */
@Component({
  selector: 'app-radar-chart',
  templateUrl: './radar-chart.component.html',
  styleUrl: './radar-chart.component.css',
})
export class RadarChartComponent {
  readonly axes = input.required<readonly RadarAxis[]>();
  /** Groups with fewer answers than this are drawn faded. */
  readonly minimumPerGroup = input(5);

  protected readonly width = WIDTH;
  protected readonly height = HEIGHT;
  protected readonly cx = CX;
  protected readonly cy = CY;

  protected readonly drawable = computed(() => this.axes().length >= 3);

  protected readonly geometry = computed(() => {
    const axes = this.axes();
    const n = axes.length;
    if (n < 3) return null;
    return {
      rings: RINGS.map((percent) => ({
        percent,
        points: toPoints(axes.map((_, i) => polar(i, n, percent))),
        labelY: CY - (RADIUS * percent) / 100,
      })),
      spokes: axes.map((_, i) => polar(i, n, 100)),
      accuracy: toPoints(axes.map((a, i) => polar(i, n, a.accuracy ?? 0))),
      confidence: toPoints(axes.map((a, i) => polar(i, n, a.confidence ?? 0))),
      dots: axes.flatMap((a, i) =>
        a.accuracy === null
          ? []
          : [{ index: i, ...polar(i, n, a.accuracy), thin: a.count < this.minimumPerGroup() }],
      ),
      labels: axes.map((a, i) => {
        const p = polar(i, n, 100, RADIUS + LABEL_GAP);
        const anchor = p.x > CX + 6 ? 'start' : p.x < CX - 6 ? 'end' : 'middle';
        return {
          x: p.x,
          y: p.y,
          anchor,
          name: a.label,
          detail:
            a.accuracy === null
              ? 'no answers yet'
              : `${a.accuracy}% right · ${a.count} answer${a.count === 1 ? '' : 's'}`,
          thin: a.count < this.minimumPerGroup(),
        };
      }),
    };
  });

  protected readonly summary = computed(() =>
    this.axes()
      .map((a) =>
        a.accuracy === null
          ? `${a.label}: no answers`
          : `${a.label}: ${a.accuracy}% right, ${a.confidence}% confident`,
      )
      .join('; '),
  );
}
