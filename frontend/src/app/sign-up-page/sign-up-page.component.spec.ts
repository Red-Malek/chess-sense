import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { SignUpPageComponent } from './sign-up-page.component';

@Component({ template: 'setup page' })
class SetupStubComponent {}

describe('SignUpPageComponent', () => {
  let http: HttpTestingController;
  let harness: RouterTestingHarness;

  const el = () => harness.routeNativeElement as HTMLElement;
  const type = (name: string, value: string) => {
    const input = el().querySelector<HTMLInputElement>(`input[formControlName="${name}"]`)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
    input.dispatchEvent(new Event('blur'));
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
          { path: 'sign-up', component: SignUpPageComponent },
          { path: 'setup', component: SetupStubComponent },
        ]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/sign-up');
  });

  afterEach(() => http.verify());

  it('reports mismatching passwords and sends nothing', async () => {
    type('username', 'ana');
    type('email', 'ana@example.com');
    type('password', 'secret-pass');
    type('confirm', 'other-pass');
    await submit();
    expect(el().textContent).toContain('The passwords do not match.');
    http.expectNone('/api/auth/register');
  });

  it('creates the account without sending the confirmation field', async () => {
    type('username', 'ana');
    type('email', 'ana@example.com');
    type('password', 'secret-pass');
    type('confirm', 'secret-pass');
    await submit();
    const req = http.expectOne('/api/auth/register');
    expect(req.request.body).toEqual({ username: 'ana', email: 'ana@example.com', password: 'secret-pass' });
    req.flush({
      accessToken: 't',
      tokenType: 'Bearer',
      expiresAt: new Date(Date.now() + 60_000).toISOString(),
      user: { id: 1, username: 'ana', email: 'ana@example.com', role: 'PLAYER', createdAt: '' },
    });
    await harness.fixture.whenStable();
    expect(el().textContent).toContain('setup page');
  });

  it('shows a conflict from the server', async () => {
    type('username', 'ana');
    type('email', 'ana@example.com');
    type('password', 'secret-pass');
    type('confirm', 'secret-pass');
    await submit();
    http
      .expectOne('/api/auth/register')
      .flush({ detail: 'This username is already taken' }, { status: 409, statusText: 'Conflict' });
    await harness.fixture.whenStable();
    harness.detectChanges();
    expect(el().textContent).toContain('This username is already taken');
  });
});
