import { DatePipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TrainingSessionService } from '../services/training-session.service';

@Component({
  selector: 'app-history-page',
  imports: [DatePipe, RouterLink],
  styleUrl: './history-page.component.css',
  templateUrl: './history-page.component.html',
})
export class HistoryPageComponent {
  protected readonly training = inject(TrainingSessionService);

  constructor() {
    this.training.loadHistory();
  }
}
