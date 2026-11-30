import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { SetupAvailability } from './setup-availability';
import { ALL_CATEGORIES, Category } from './setup-config.model';

const position = (
  id: number,
  difficulty: string,
  gamePhase: string,
  ...categoryNames: string[]
) => ({
  id,
  fen: 'x',
  difficulty,
  gamePhase,
  categories: categoryNames.map((name, i) => ({ id: id * 10 + i, name, description: null })),
});

describe('SetupAvailability', () => {
  let availability: SetupAvailability;

  const count = (
    categories: readonly Category[] = ALL_CATEGORIES,
    difficulty: 'ALL' | 'EASY' | 'INTERMEDIATE' | 'ADVANCED' = 'ALL',
    phase: 'ALL' | 'OPENING' | 'MIDDLEGAME' | 'ENDGAME' = 'ALL',
  ) => availability.countMatching({ categories, difficulty, phase });

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    availability = TestBed.inject(SetupAvailability);
    availability.load();
    TestBed.inject(HttpTestingController)
      .expectOne('/api/positions')
      .flush([
        position(1, 'EASY', 'OPENING', 'Tactical'),
        position(2, 'EASY', 'ENDGAME', 'Positional', 'Defensive'),
        position(3, 'ADVANCED', 'ENDGAME', 'Technical'),
        position(4, 'INTERMEDIATE', 'MIDDLEGAME', 'Tactical'),
        position(5, 'EASY', 'MIDDLEGAME', 'Custom'),
      ]);
  });

  it('counts everything when no filter restricts', () => {
    expect(count()).toBe(5);
  });

  it('filters by difficulty and by game phase', () => {
    expect(count(ALL_CATEGORIES, 'EASY')).toBe(3);
    expect(count(ALL_CATEGORIES, 'INTERMEDIATE')).toBe(1);
    expect(count(ALL_CATEGORIES, 'ALL', 'ENDGAME')).toBe(2);
    expect(count(ALL_CATEGORIES, 'EASY', 'ENDGAME')).toBe(1);
  });

  it('matches a position when it has at least one selected category', () => {
    expect(count(['TACTICAL'])).toBe(2);
    expect(count(['POSITIONAL', 'TECHNICAL'])).toBe(2);
    expect(count(['DEFENSIVE'])).toBe(1);
  });

  it('combines category, difficulty and phase', () => {
    expect(count(['DEFENSIVE'], 'ADVANCED')).toBe(0);
    expect(count(['TACTICAL'], 'EASY', 'OPENING')).toBe(1);
  });

  it('only counts positions in unlisted categories while every category is selected', () => {
    expect(count(ALL_CATEGORIES)).toBe(5);
    expect(count(['TACTICAL', 'POSITIONAL', 'DEFENSIVE'])).toBe(3);
  });
});
