import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Progress } from '../models/progress.model';

/** Loads the signed-in player's statistics. All numbers are computed by the backend. */
@Injectable({ providedIn: 'root' })
export class ProgressService {
  private readonly http = inject(HttpClient);

  readonly progress = signal<Progress | null>(null);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.http.get<Progress>('/api/progress').subscribe({
      next: (progress) => {
        this.progress.set(progress);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('Could not load your progress.');
        this.loading.set(false);
      },
    });
  }
}
