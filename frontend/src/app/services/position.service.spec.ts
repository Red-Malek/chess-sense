import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { PositionService } from './position.service';

describe('PositionService', () => {
  let service: PositionService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(PositionService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('loads the positions from the API', () => {
    service.load();
    expect(service.loading()).toBe(true);

    http.expectOne('/api/positions').flush([
      { id: 1, fen: 'a', difficulty: 'EASY', gamePhase: 'OPENING', categories: [] },
      { id: 2, fen: 'b', difficulty: 'ADVANCED', gamePhase: 'ENDGAME', categories: [] },
    ]);

    expect(service.positions()).toHaveLength(2);
    expect(service.positions()[1].fen).toBe('b');
    expect(service.loading()).toBe(false);
    expect(service.error()).toBeNull();
  });

  it('reports an error when the request fails', () => {
    service.load();
    http.expectOne('/api/positions').flush(null, { status: 500, statusText: 'Server Error' });

    expect(service.positions()).toEqual([]);
    expect(service.loading()).toBe(false);
    expect(service.error()).toBe('Could not load positions.');
  });
});
