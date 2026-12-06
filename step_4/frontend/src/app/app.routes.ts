import type { Routes } from '@angular/router';

import { authGuard } from './core/auth/auth.guard';
import { guestGuard } from './core/auth/guest.guard';
import { roleGuard } from './core/auth/role.guard';
import { PublicShell } from './layout/public-shell/public-shell';
import { StaffShell } from './layout/staff-shell/staff-shell';

export const routes: Routes = [
  {
    path: '',
    component: PublicShell,
    children: [
      {
        path: '',
        loadComponent: () =>
          import('./features/public/landing/landing-page').then((module) => module.LandingPage),
        title: 'Главная',
      },
      {
        path: 'spots',
        loadComponent: () =>
          import('./features/public/spots/spot-list-page').then((module) => module.SpotListPage),
        title: 'Точки проката',
      },
      {
        path: 'spots/:id',
        loadComponent: () =>
          import('./features/public/spots/spot-detail-page').then(
            (module) => module.SpotDetailPage,
          ),
        title: 'Точка проката',
      },
      {
        path: 'types',
        loadComponent: () =>
          import('./features/public/types/type-list-page').then((module) => module.TypeListPage),
        title: 'Типы инвентаря',
      },
      {
        path: 'search',
        loadComponent: () =>
          import('./features/public/search/search-page').then((module) => module.SearchPage),
        title: 'Поиск инвентаря',
      },
      {
        path: 'login',
        canActivate: [guestGuard],
        loadComponent: () =>
          import('./features/auth/login-page/login-page').then((module) => module.LoginPage),
        title: 'Вход',
      },
      {
        path: 'register',
        canActivate: [guestGuard],
        loadComponent: () =>
          import('./features/auth/register-page/register-page').then(
            (module) => module.RegisterPage,
          ),
        title: 'Регистрация',
      },
      {
        path: 'profile',
        canActivate: [authGuard],
        loadComponent: () =>
          import('./features/auth/profile/profile-page').then((module) => module.ProfilePage),
        title: 'Профиль',
      },
      {
        path: 'forbidden',
        loadComponent: () =>
          import('./shared/pages/forbidden-page/forbidden-page').then(
            (module) => module.ForbiddenPage,
          ),
        title: 'Недостаточно прав',
      },
    ],
  },
  {
    path: 'app',
    component: StaffShell,
    canActivate: [authGuard, roleGuard(['EMPLOYEE', 'MANAGER'])],
    children: [
      {
        path: '',
        loadComponent: () =>
          import('./features/shell/overview-placeholder/overview-placeholder').then(
            (module) => module.OverviewPlaceholder,
          ),
        title: 'Обзор',
      },
    ],
  },
  {
    path: '**',
    loadComponent: () =>
      import('./shared/pages/not-found-page/not-found-page').then(
        (module) => module.NotFoundPage,
      ),
    title: 'Страница не найдена',
  },
];
