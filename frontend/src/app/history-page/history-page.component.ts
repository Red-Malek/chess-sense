import { DatePipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TrainingSessionService } from '../services/training-session.service';
import { describeConfiguration } from './session-configuration';

@Component({
  selector: 'app-history-page',
  imports: [DatePipe, RouterLink],
  styleUrl: './history-page.component.css',
  templateUrl: './history-page.component.html',
})
export class HistoryPageComponent {
  protected readonly training = inject(TrainingSessionService);
  protected readonly describe = describeConfiguration;

  constructor() {
    this.training.loadHistory();
  }
}
