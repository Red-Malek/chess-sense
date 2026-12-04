import { Routes } from '@angular/router';
import { authGuard, guestGuard } from './auth/auth.guard';

const placeholder = (title: string) => ({
  loadComponent: () =>
    import('./placeholder-page/placeholder-page.component').then((m) => m.PlaceholderPageComponent),
  data: { title },
});

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    loadComponent: () => import('./home-page/home-page.component').then((m) => m.HomePageComponent),
  },
  {
    path: 'sign-in',
    canActivate: [guestGuard],
    loadComponent: () =>
      import('./sign-in-page/sign-in-page.component').then((m) => m.SignInPageComponent),
  },
  {
    path: 'sign-up',
    canActivate: [guestGuard],
    loadComponent: () =>
      import('./sign-up-page/sign-up-page.component').then((m) => m.SignUpPageComponent),
  },
  {
    // everything below belongs to a signed-in player
    path: '',
    canActivateChild: [authGuard],
    children: [
      {
        path: 'setup',
        loadComponent: () =>
          import('./setup-page/setup-page.component').then((m) => m.SetupPageComponent),
      },
      { path: 'session', pathMatch: 'full', redirectTo: 'setup' },
      {
        path: 'session/:id',
        loadComponent: () =>
          import('./session-page/session-page.component').then((m) => m.SessionPageComponent),
      },
      {
        path: 'session/:id/results',
        loadComponent: () =>
          import('./results-page/results-page.component').then((m) => m.ResultsPageComponent),
      },
      {
        path: 'history',
        loadComponent: () =>
          import('./history-page/history-page.component').then((m) => m.HistoryPageComponent),
      },
      {
        path: 'progress',
        loadComponent: () =>
          import('./progress-page/progress-page.component').then((m) => m.ProgressPageComponent),
      },
      {
        path: 'profile',
        loadComponent: () =>
          import('./profile-page/profile-page.component').then((m) => m.ProfilePageComponent),
      },
    ],
  },
  { path: 'guide', ...placeholder('Guide') },
  { path: '**', redirectTo: '' },
];
