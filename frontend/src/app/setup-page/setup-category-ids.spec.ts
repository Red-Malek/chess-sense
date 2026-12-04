import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { SetupAvailability } from './setup-availability';

const IDS: Record<string, number> = { Tactical: 1, Positional: 2, Defensive: 3, Technical: 4 };

const position = (id: number, ...names: string[]) => ({
  id,
  fen: 'x',
  difficulty: 'EASY',
  gamePhase: 'OPENING',
  categories: names.map((name) => ({ id: IDS[name], name, description: null })),
});

describe('SetupAvailability.categoryIdsFor', () => {
  let availability: SetupAvailability;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    availability = TestBed.inject(SetupAvailability);
    availability.load();
    TestBed.inject(HttpTestingController)
      .expectOne('/api/positions')
      .flush([
        position(1, 'Tactical'),
        position(2, 'Positional', 'Defensive'),
        position(3, 'Technical'),
        position(4, 'Tactical'),
      ]);
  });

  it('returns the distinct ids of the selected categories in ascending order', () => {
    expect(availability.categoryIdsFor(['DEFENSIVE', 'TACTICAL'])).toEqual([1, 3]);
  });

  it('returns nothing for a category no position uses', () => {
    expect(availability.categoryIdsFor([])).toEqual([]);
  });
});
