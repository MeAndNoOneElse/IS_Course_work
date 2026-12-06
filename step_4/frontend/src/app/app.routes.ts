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
        path: 'my/bookings',
        canActivate: [authGuard, roleGuard(['CLIENT'])],
        loadComponent: () =>
          import('./features/client/bookings/my-bookings-page').then(
            (module) => module.MyBookingsPage,
          ),
        title: 'Мои брони',
      },
      {
        path: 'my/bookings/:id',
        canActivate: [authGuard, roleGuard(['CLIENT'])],
        loadComponent: () =>
          import('./features/client/bookings/my-booking-detail-page').then(
            (module) => module.MyBookingDetailPage,
          ),
        title: 'Бронь',
      },
      {
        path: 'my/rents',
        canActivate: [authGuard, roleGuard(['CLIENT'])],
        loadComponent: () =>
          import('./features/client/rents/my-rents-page').then((module) => module.MyRentsPage),
        title: 'Мои аренды',
      },
      {
        path: 'my/rents/:id',
        canActivate: [authGuard, roleGuard(['CLIENT'])],
        loadComponent: () =>
          import('./features/client/rents/my-rent-detail-page').then(
            (module) => module.MyRentDetailPage,
          ),
        title: 'Аренда',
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
          import('./features/staff/overview/overview-page').then((module) => module.OverviewPage),
        title: 'Обзор',
      },
      {
        path: 'bookings',
        loadComponent: () =>
          import('./features/staff/bookings/staff-bookings-page').then(
            (module) => module.StaffBookingsPage,
          ),
        title: 'Брони точки',
      },
      {
        path: 'bookings/:id',
        loadComponent: () =>
          import('./features/staff/bookings/staff-booking-detail-page').then(
            (module) => module.StaffBookingDetailPage,
          ),
        title: 'Карточка брони',
      },
      {
        path: 'rents',
        loadComponent: () =>
          import('./features/staff/rents/staff-rents-page').then(
            (module) => module.StaffRentsPage,
          ),
        title: 'Аренды точки',
      },
      {
        path: 'rents/:id',
        loadComponent: () =>
          import('./features/staff/rents/staff-rent-detail-page').then(
            (module) => module.StaffRentDetailPage,
          ),
        title: 'Карточка аренды',
      },
      {
        path: 'inventory',
        loadComponent: () =>
          import('./features/staff/inventory/inventory-list-page').then(
            (module) => module.InventoryListPage,
          ),
        title: 'Инвентарь',
      },
      {
        path: 'inventory/attention',
        canActivate: [roleGuard(['MANAGER'])],
        loadComponent: () =>
          import('./features/staff/inventory/inventory-attention-page').then(
            (module) => module.InventoryAttentionPage,
          ),
        title: 'Требует внимания',
      },
      {
        path: 'inventory/:id',
        loadComponent: () =>
          import('./features/staff/inventory/inventory-detail-page').then(
            (module) => module.InventoryDetailPage,
          ),
        title: 'Карточка инвентаря',
      },
      {
        path: 'repairs',
        loadComponent: () =>
          import('./features/staff/repairs/repairs-list-page').then(
            (module) => module.RepairsListPage,
          ),
        title: 'Заявки на ремонт',
      },
      {
        path: 'repairs/:id',
        loadComponent: () =>
          import('./features/staff/repairs/repair-detail-page').then(
            (module) => module.RepairDetailPage,
          ),
        title: 'Заявка на ремонт',
      },
      {
        path: 'transfers',
        loadComponent: () =>
          import('./features/staff/transfers/transfers-list-page').then(
            (module) => module.TransfersListPage,
          ),
        title: 'Перевозки',
      },
      {
        path: 'transfers/new',
        canActivate: [roleGuard(['MANAGER'])],
        loadComponent: () =>
          import('./features/staff/transfers/transfer-create-page').then(
            (module) => module.TransferCreatePage,
          ),
        title: 'Новая перевозка',
      },
      {
        path: 'transfers/:id',
        loadComponent: () =>
          import('./features/staff/transfers/transfer-detail-page').then(
            (module) => module.TransferDetailPage,
          ),
        title: 'Карточка перевозки',
      },
      {
        path: 'notifications',
        loadComponent: () =>
          import('./features/staff/notifications/notifications-page').then(
            (module) => module.NotificationsPage,
          ),
        title: 'Уведомления',
      },
      {
        path: 'analytics',
        canActivate: [roleGuard(['MANAGER'])],
        loadComponent: () =>
          import('./features/staff/analytics/analytics-dashboard-page').then(
            (module) => module.AnalyticsDashboardPage,
          ),
        title: 'Аналитика',
      },
      {
        path: 'analytics/reports',
        canActivate: [roleGuard(['MANAGER'])],
        loadComponent: () =>
          import('./features/staff/analytics/reports-page').then((module) => module.ReportsPage),
        title: 'Отчёты',
      },
      {
        path: 'analytics/forecast',
        canActivate: [roleGuard(['MANAGER'])],
        loadComponent: () =>
          import('./features/staff/analytics/forecast-page').then(
            (module) => module.ForecastPage,
          ),
        title: 'Прогноз спроса',
      },
      {
        path: 'analytics/transfers',
        canActivate: [roleGuard(['MANAGER'])],
        loadComponent: () =>
          import('./features/staff/analytics/transfer-advice-page').then(
            (module) => module.TransferAdvicePage,
          ),
        title: 'Рекомендации по перевозкам',
      },
      {
        path: 'admin/employees',
        canActivate: [roleGuard(['MANAGER'])],
        loadComponent: () =>
          import('./features/staff/admin/employees-page').then((module) => module.EmployeesPage),
        title: 'Сотрудники',
      },
      {
        path: 'admin/spots',
        canActivate: [roleGuard(['MANAGER'])],
        loadComponent: () =>
          import('./features/staff/admin/spots-page').then((module) => module.SpotsPage),
        title: 'Точки проката',
      },
      {
        path: 'admin/types',
        canActivate: [roleGuard(['MANAGER'])],
        loadComponent: () =>
          import('./features/staff/admin/types-page').then((module) => module.TypesPage),
        title: 'Типы инвентаря',
      },
      {
        path: 'admin/repair-centers',
        canActivate: [roleGuard(['MANAGER'])],
        loadComponent: () =>
          import('./features/staff/admin/repair-centers-page').then(
            (module) => module.RepairCentersPage,
          ),
        title: 'Пункты ремонта',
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
