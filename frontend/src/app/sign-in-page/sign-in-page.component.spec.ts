import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { SignInPageComponent, safeReturnUrl } from './sign-in-page.component';
import { Component } from '@angular/core';

@Component({ template: 'target page' })
class TargetComponent {}

describe('SignInPageComponent', () => {
  let http: HttpTestingController;
  let harness: RouterTestingHarness;

  const el = () => harness.routeNativeElement as HTMLElement;
  const type = (name: string, value: string) => {
    const input = el().querySelector<HTMLInputElement>(`input[formControlName="${name}"]`)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  };
  const submit = async () => {
    el().querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    await harness.fixture.whenStable();
    harness.detectChanges();
  };

  beforeEach(async () => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([
          { path: 'sign-in', component: SignInPageComponent },
          { path: 'history', component: TargetComponent },
        ]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    harness = await RouterTestingHarness.create();
  });

  afterEach(() => http.verify());

  it('does not call the server while the form is invalid', async () => {
    await harness.navigateByUrl('/sign-in');
    type('email', 'not-an-email');
    await submit();
    expect(el().textContent).toContain('Enter a valid email address.');
    http.expectNone('/api/auth/login');
  });

  it('signs in and returns to the page that asked for it', async () => {
    await harness.navigateByUrl('/sign-in?returnUrl=%2Fhistory');
    type('email', 'ana@example.com');
    type('password', 'secret-pass');
    await submit();
    const req = http.expectOne('/api/auth/login');
    expect(req.request.body).toEqual({ email: 'ana@example.com', password: 'secret-pass' });
    req.flush({
      accessToken: 't',
      tokenType: 'Bearer',
      expiresAt: new Date(Date.now() + 60_000).toISOString(),
      user: { id: 1, username: 'ana', email: 'ana@example.com', role: 'PLAYER', createdAt: '' },
    });
    await harness.fixture.whenStable();
    expect(el().textContent).toContain('target page');
  });

  it('shows the server message for wrong credentials', async () => {
    await harness.navigateByUrl('/sign-in');
    type('email', 'ana@example.com');
    type('password', 'wrong-pass');
    await submit();
    http
      .expectOne('/api/auth/login')
      .flush({ detail: 'Invalid email or password' }, { status: 401, statusText: 'Unauthorized' });
    await harness.fixture.whenStable();
    harness.detectChanges();
    expect(el().textContent).toContain('Invalid email or password');
  });

  it('only returns to same-site paths', () => {
    expect(safeReturnUrl('/history')).toBe('/history');
    expect(safeReturnUrl('https://evil.example')).toBe('/setup');
    expect(safeReturnUrl('//evil.example')).toBe('/setup');
    expect(safeReturnUrl(null)).toBe('/setup');
  });
});
