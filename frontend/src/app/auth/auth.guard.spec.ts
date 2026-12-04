import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { AuthStateService } from './auth-state.service';
import { authGuard, guestGuard } from './auth.guard';

describe('auth guards', () => {
  let token: string | null;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: AuthStateService, useValue: { token: () => token } }],
    });
  });

  const run = (guard: typeof authGuard, url = '/history') =>
    TestBed.runInInjectionContext(() =>
      guard({} as ActivatedRouteSnapshot, { url } as RouterStateSnapshot),
    );

  it('lets signed-in players through', () => {
    token = 't';
    expect(run(authGuard)).toBe(true);
  });

  it('sends anonymous visitors to sign-in with a return URL', () => {
    token = null;
    const result = run(authGuard, '/session/3') as UrlTree;
    expect(TestBed.inject(Router).serializeUrl(result)).toBe('/sign-in?returnUrl=%2Fsession%2F3');
  });

  it('keeps signed-in players away from sign-in and sign-up', () => {
    token = 't';
    expect(TestBed.inject(Router).serializeUrl(run(guestGuard) as UrlTree)).toBe('/');
    token = null;
    expect(run(guestGuard)).toBe(true);
  });
});
