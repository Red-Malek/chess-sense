import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { AuthStateService } from './auth-state.service';
import { authInterceptor } from './auth.interceptor';

describe('authInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  let token: string | null;
  const signOut = vi.fn();

  beforeEach(() => {
    token = 'abc';
    signOut.mockReset();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: AuthStateService, useValue: { token: () => token, signOut } },
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  it('adds the bearer token to API calls', () => {
    http.get('/api/sessions').subscribe();
    expect(backend.expectOne('/api/sessions').request.headers.get('Authorization')).toBe('Bearer abc');
  });

  it('does not send the token to login, register or other hosts', () => {
    http.post('/api/auth/login', {}).subscribe();
    http.get('https://example.com/api/x').subscribe();
    expect(backend.expectOne('/api/auth/login').request.headers.has('Authorization')).toBe(false);
    expect(backend.expectOne('https://example.com/api/x').request.headers.has('Authorization')).toBe(false);
  });

  it('signs out and goes to sign-in when the server rejects the token', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    http.get('/api/sessions').subscribe({ error: () => undefined });
    backend.expectOne('/api/sessions').flush(null, { status: 401, statusText: 'Unauthorized' });
    expect(signOut).toHaveBeenCalled();
    expect(navigate).toHaveBeenCalledWith(['/sign-in'], expect.anything());
  });

  it('leaves 401 from login alone (wrong password)', () => {
    token = null;
    http.post('/api/auth/login', {}).subscribe({ error: () => undefined });
    backend.expectOne('/api/auth/login').flush(null, { status: 401, statusText: 'Unauthorized' });
    expect(signOut).not.toHaveBeenCalled();
  });
});
