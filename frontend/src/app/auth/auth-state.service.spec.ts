import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthResponse } from '../models/auth.model';
import { AUTH_STORAGE_KEY, AuthStateService } from './auth-state.service';

const response = (expiresAt: string): AuthResponse => ({
  accessToken: 'token-123',
  tokenType: 'Bearer',
  expiresAt,
  user: { id: 1, username: 'ana', email: 'ana@example.com', role: 'PLAYER', createdAt: '2026-01-01T00:00:00Z' },
});

const future = () => new Date(Date.now() + 3_600_000).toISOString();

describe('AuthStateService', () => {
  let http: HttpTestingController;

  function create(): AuthStateService {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    return TestBed.inject(AuthStateService);
  }

  beforeEach(() => localStorage.clear());
  afterEach(() => http.verify());

  it('starts signed out', () => {
    const auth = create();
    expect(auth.loggedIn()).toBe(false);
    expect(auth.token()).toBeNull();
  });

  it('signs in, keeps the token and survives a reload', () => {
    const auth = create();
    auth.login({ email: 'ana@example.com', password: 'secret-pass' }).subscribe();
    const req = http.expectOne('/api/auth/login');
    expect(req.request.method).toBe('POST');
    req.flush(response(future()));

    expect(auth.loggedIn()).toBe(true);
    expect(auth.token()).toBe('token-123');
    expect(auth.user()?.username).toBe('ana');
    expect(JSON.parse(localStorage.getItem(AUTH_STORAGE_KEY)!).token).toBe('token-123');

    TestBed.resetTestingModule();
    const reloaded = create();
    expect(reloaded.loggedIn()).toBe(true);
  });

  it('registers through POST /api/auth/register', () => {
    const auth = create();
    auth.register({ username: 'ana', email: 'ana@example.com', password: 'secret-pass' }).subscribe();
    http.expectOne('/api/auth/register').flush(response(future()));
    expect(auth.isAdmin()).toBe(false);
    expect(auth.loggedIn()).toBe(true);
  });

  it('forgets an expired token', () => {
    localStorage.setItem(
      AUTH_STORAGE_KEY,
      JSON.stringify({ token: 'old', expiresAt: '2000-01-01T00:00:00Z', user: response('x').user }),
    );
    const auth = create();
    expect(auth.loggedIn()).toBe(false);
    expect(localStorage.getItem(AUTH_STORAGE_KEY)).toBeNull();
  });

  it('signs out', () => {
    const auth = create();
    auth.login({ email: 'a@b.c', password: 'x' }).subscribe();
    http.expectOne('/api/auth/login').flush(response(future()));
    auth.signOut();
    expect(auth.loggedIn()).toBe(false);
    expect(localStorage.getItem(AUTH_STORAGE_KEY)).toBeNull();
  });
});
