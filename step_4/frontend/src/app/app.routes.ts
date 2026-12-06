import type { Routes } from '@angular/router';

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
          import('./features/shell/home-placeholder/home-placeholder').then(
            (module) => module.HomePlaceholder,
          ),
        title: 'Главная',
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
