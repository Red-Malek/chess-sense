import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CalibrationLabelPipe } from '../pipes/calibration-label.pipe';
import { ProgressService } from '../services/progress.service';
import { BreakdownTableComponent } from './breakdown-table/breakdown-table.component';
import { CalibrationChartComponent } from './calibration-chart/calibration-chart.component';
import { RadarAxis, toRadarAxes } from './radar-chart/radar-axes';
import { RadarChartComponent } from './radar-chart/radar-chart.component';

const KEY_LABELS: Record<string, string> = {
  EASY: 'Easy',
  INTERMEDIATE: 'Intermediate',
  ADVANCED: 'Advanced',
  OPENING: 'Opening',
  MIDDLEGAME: 'Middlegame',
  ENDGAME: 'Endgame',
};

type RadarGroup = 'category' | 'gamePhase' | 'difficulty';

const RADAR_GROUPS: { key: RadarGroup; label: string }[] = [
  { key: 'category', label: 'Category' },
  { key: 'gamePhase', label: 'Game phase' },
  { key: 'difficulty', label: 'Difficulty' },
];

@Component({
  selector: 'app-progress-page',
  imports: [
    RouterLink,
    DatePipe,
    CalibrationLabelPipe,
    CalibrationChartComponent,
    BreakdownTableComponent,
    RadarChartComponent,
  ],
  templateUrl: './progress-page.component.html',
  styleUrl: './progress-page.component.css',
})
export class ProgressPageComponent {
  protected readonly service = inject(ProgressService);
  protected readonly labels = KEY_LABELS;
  protected readonly radarGroups = RADAR_GROUPS;
  protected readonly radarGroup = signal<RadarGroup>('category');

  /** Axes of the strengths radar for the selected grouping. */
  protected readonly radarAxes = computed<RadarAxis[]>(() => {
    const p = this.service.progress();
    if (!p) return [];
    switch (this.radarGroup()) {
      case 'category':
        return toRadarAxes(p.byCategory);
      case 'gamePhase':
        return toRadarAxes(p.byGamePhase, KEY_LABELS, ['OPENING', 'MIDDLEGAME', 'ENDGAME']);
      case 'difficulty':
        return toRadarAxes(p.byDifficulty, KEY_LABELS, ['EASY', 'INTERMEDIATE', 'ADVANCED']);
    }
  });

  /** One sentence that explains the overall calibration gap in plain words. */
  protected readonly summary = computed(() => {
    const t = this.service.progress()?.totals;
    if (!t || t.evaluatedPositions === 0) return null;
    const min = this.service.progress()!.thresholds.minimumOverall;
    switch (t.calibrationLabel) {
      case 'OVERCONFIDENT':
        return `On average you claim ${t.averageConfidence}% confidence but are right ${t.accuracy}% of the time: you are overconfident by ${t.calibrationGap} points.`;
      case 'UNDERCONFIDENT':
        return `You are right ${t.accuracy}% of the time but only claim ${t.averageConfidence}%: you can trust your judgement more.`;
      case 'WELL_CALIBRATED':
        return `Your confidence (${t.averageConfidence}%) matches your accuracy (${t.accuracy}%) within ${this.service.progress()!.thresholds.wellCalibratedWithin} points.`;
      default:
        return `Evaluate at least ${min} positions before drawing conclusions about your calibration.`;
    }
  });

  constructor() {
    this.service.load();
  }
}
