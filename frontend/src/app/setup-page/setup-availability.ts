import { Injectable, inject } from '@angular/core';
import { CatalogPosition } from '../models/catalog-position.model';
import { PositionService } from '../services/position.service';
import { ALL_CATEGORIES, Category, Difficulty, GamePhase } from './setup-config.model';

export interface SetupFilters {
  categories: readonly Category[];
  difficulty: Difficulty;
  phase: GamePhase;
}

/**
 * Counts the positions that match the setup filters, using the same rules as the backend:
 * an open filter ("All") restricts nothing, and a position matches the category filter when it
 * has at least one selected category. With every category selected the category filter is
 * open, so positions in categories the setup page does not list are still counted.
 */
@Injectable({ providedIn: 'root' })
export class SetupAvailability {
  private readonly positionService = inject(PositionService);

  readonly loading = this.positionService.loading;
  readonly error = this.positionService.error;

  load(): void {
    this.positionService.load();
  }

  countMatching(filters: SetupFilters): number {
    return this.positionService.positions().filter((p) => matches(p, filters)).length;
  }
}

function matches(position: CatalogPosition, filters: SetupFilters): boolean {
  if (filters.difficulty !== 'ALL' && position.difficulty !== filters.difficulty) return false;
  if (filters.phase !== 'ALL' && position.gamePhase !== filters.phase) return false;
  if (filters.categories.length >= ALL_CATEGORIES.length) return true;
  return position.categories.some((c) =>
    filters.categories.includes(c.name.toUpperCase() as Category),
  );
}
