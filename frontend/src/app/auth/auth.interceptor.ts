import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { AuthStateService } from './auth-state.service';

const PUBLIC = ['/api/auth/login', '/api/auth/register'];

/**
 * Adds "Authorization: Bearer <token>" to API calls. A 401 on an authenticated call means the
 * token is no longer accepted: sign out and go to the sign-in page, keeping the current URL.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthStateService);
  const router = inject(Router);
  const isApi = req.url.startsWith('/api/');
  const token = isApi && !PUBLIC.includes(req.url) ? auth.token() : null;
  const request = token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;

  return next(request).pipe(
    catchError((err: unknown) => {
      if (token && err instanceof HttpErrorResponse && err.status === 401) {
        auth.signOut();
        void router.navigate(['/sign-in'], { queryParams: { returnUrl: router.url } });
      }
      return throwError(() => err);
    }),
  );
};
