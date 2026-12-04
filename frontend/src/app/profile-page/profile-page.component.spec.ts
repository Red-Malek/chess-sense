import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AUTH_STORAGE_KEY } from '../auth/auth-state.service';
import { ProfilePageComponent } from './profile-page.component';

const USER = { id: 1, username: 'ana', email: 'ana@example.com', role: 'PLAYER', createdAt: '2026-03-01T00:00:00Z' };

describe('ProfilePageComponent', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<ProfilePageComponent>;
  const el = () => fixture.nativeElement as HTMLElement;

  beforeEach(async () => {
    localStorage.setItem(
      AUTH_STORAGE_KEY,
      JSON.stringify({ token: 't', expiresAt: new Date(Date.now() + 60_000).toISOString(), user: USER }),
    );
    TestBed.configureTestingModule({
      imports: [ProfilePageComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ProfilePageComponent);
    http.expectOne('/api/auth/me').flush({ ...USER, username: 'ana_fresh' });
    await fixture.whenStable();
  });

  afterEach(() => {
    http.verify();
    localStorage.clear();
  });

  it('shows the profile loaded from the server', () => {
    expect(el().textContent).toContain('ana_fresh');
    expect(el().textContent).toContain('ana@example.com');
    expect(el().textContent).toContain('Player');
  });

  it('saves a new username', async () => {
    const input = el().querySelector<HTMLInputElement>('input[formControlName="username"]')!;
    input.value = 'ana2';
    input.dispatchEvent(new Event('input'));
    el().querySelectorAll<HTMLButtonElement>('button[type="submit"]')[0].click();
    const req = http.expectOne('/api/auth/me');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ username: 'ana2' });
    req.flush({ ...USER, username: 'ana2' });
    await fixture.whenStable();
    expect(el().textContent).toContain('Profile saved.');
  });
});
