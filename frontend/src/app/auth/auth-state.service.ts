import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { AuthResponse, AuthUser, LoginRequest, RegisterRequest } from '../models/auth.model';

export const AUTH_STORAGE_KEY = 'chesssense.auth';

interface StoredAuth {
  token: string;
  expiresAt: string;
  user: AuthUser;
}

/**
 * Who is signed in. The backend issues a signed JWT; this service keeps it (and the profile)
 * in localStorage so a reload stays signed in until the token expires. The token is only a
 * credential: every authorization decision is made again by the backend.
 */
@Injectable({ providedIn: 'root' })
export class AuthStateService {
  private readonly http = inject(HttpClient);
  private readonly state = signal<StoredAuth | null>(AuthStateService.restore());

  readonly user = computed(() => this.state()?.user ?? null);
  readonly loggedIn = computed(() => this.state() !== null);
  readonly isAdmin = computed(() => this.state()?.user.role === 'ADMIN');

  /** The bearer token, or null when signed out or expired. */
  token(): string | null {
    const current = this.state();
    if (!current) return null;
    if (AuthStateService.expired(current)) {
      this.signOut();
      return null;
    }
    return current.token;
  }

  login(request: LoginRequest): Observable<AuthResponse> {
    return this.http.post<AuthResponse>('/api/auth/login', request).pipe(tap((r) => this.accept(r)));
  }

  register(request: RegisterRequest): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>('/api/auth/register', request)
      .pipe(tap((r) => this.accept(r)));
  }

  /** Reloads the profile from the server, e.g. after it was edited. */
  refreshProfile(): Observable<AuthUser> {
    return this.http.get<AuthUser>('/api/auth/me').pipe(tap((user) => this.updateUser(user)));
  }

  updateUser(user: AuthUser): void {
    const current = this.state();
    if (!current) return;
    this.save({ ...current, user });
  }

  signOut(): void {
    try {
      localStorage.removeItem(AUTH_STORAGE_KEY);
    } catch {
      // storage unavailable; the in-memory state below is enough
    }
    this.state.set(null);
  }

  private accept(response: AuthResponse): void {
    this.save({ token: response.accessToken, expiresAt: response.expiresAt, user: response.user });
  }

  private save(auth: StoredAuth): void {
    try {
      localStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify(auth));
    } catch {
      // private mode: stay signed in for this page only
    }
    this.state.set(auth);
  }

  private static expired(auth: StoredAuth): boolean {
    return !(Date.parse(auth.expiresAt) > Date.now());
  }

  private static restore(): StoredAuth | null {
    try {
      const raw = localStorage.getItem(AUTH_STORAGE_KEY);
      if (!raw) return null;
      const parsed = JSON.parse(raw) as StoredAuth;
      if (!parsed?.token || !parsed.user || AuthStateService.expired(parsed)) {
        localStorage.removeItem(AUTH_STORAGE_KEY);
        return null;
      }
      return parsed;
    } catch {
      return null;
    }
  }
}
