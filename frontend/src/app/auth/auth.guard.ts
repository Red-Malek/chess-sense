import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthStateService } from './auth-state.service';

/** Pages for signed-in players. Others are sent to sign in and come back afterwards. */
export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthStateService);
  if (auth.token()) return true;
  return inject(Router).createUrlTree(['/sign-in'], { queryParams: { returnUrl: state.url } });
};

/** Sign-in and sign-up make no sense when already signed in. */
export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthStateService);
  return auth.token() ? inject(Router).createUrlTree(['/']) : true;
};
