import type { Route } from '@angular/router';

import { authGuard } from '@core/auth/auth.guard';
import { routes } from './app.routes';
import { PublicShell } from './layout/public-shell/public-shell';
import { StaffShell } from './layout/staff-shell/staff-shell';
import { OverviewPage } from './features/staff/overview/overview-page';
import { StaffBookingsPage } from './features/staff/bookings/staff-bookings-page';
import { StaffBookingDetailPage } from './features/staff/bookings/staff-booking-detail-page';
import { StaffRentsPage } from './features/staff/rents/staff-rents-page';
import { StaffRentDetailPage } from './features/staff/rents/staff-rent-detail-page';

async function resolveLoadComponent(route: Route | undefined): Promise<unknown> {
  if (!route?.loadComponent) {
    throw new Error(`Route ${route?.path ?? '<unknown>'} has no loadComponent`);
  }
  const loaded = await route.loadComponent();
  if (loaded && typeof loaded === 'object' && 'default' in loaded) {
    return (loaded as { default: unknown }).default;
  }
  return loaded;
}

function publicRoute(): Route {
  const route = routes.find((candidate: Route) => candidate.path === '');
  if (!route) {
    throw new Error('Public shell route not found');
  }
  return route;
}

function appRoute(): Route {
  const route = routes.find((candidate: Route) => candidate.path === 'app');
  if (!route) {
    throw new Error('App route not found');
  }
  return route;
}

function appChild(path: string): Route | undefined {
  return appRoute().children?.find((route: Route) => route.path === path);
}

// Covers PLAYBOOK §6.1/§8 M5 routes, Module M5.
describe('app.routes (M5 additions)', () => {
  it('replaces /app child with OverviewPage under StaffShell', async () => {
    expect(appRoute().component).toBe(StaffShell);
    expect(await resolveLoadComponent(appChild(''))).toBe(OverviewPage);
  });

  it('adds /app/bookings and /app/bookings/:id', async () => {
    const list = appChild('bookings');
    const detail = appChild('bookings/:id');

    expect(await resolveLoadComponent(list)).toBe(StaffBookingsPage);
    expect(await resolveLoadComponent(detail)).toBe(StaffBookingDetailPage);
  });

  it('adds /app/rents and /app/rents/:id', async () => {
    const list = appChild('rents');
    const detail = appChild('rents/:id');

    expect(await resolveLoadComponent(list)).toBe(StaffRentsPage);
    expect(await resolveLoadComponent(detail)).toBe(StaffRentDetailPage);
  });

  it('declares list routes before detail routes', () => {
    const children = appRoute().children ?? [];
    const bookings = children.findIndex((route: Route) => route.path === 'bookings');
    const bookingDetail = children.findIndex((route: Route) => route.path === 'bookings/:id');
    const rents = children.findIndex((route: Route) => route.path === 'rents');
    const rentDetail = children.findIndex((route: Route) => route.path === 'rents/:id');

    expect(bookings).toBeGreaterThanOrEqual(0);
    expect(bookingDetail).toBeGreaterThan(bookings);
    expect(rents).toBeGreaterThanOrEqual(0);
    expect(rentDetail).toBeGreaterThan(rents);
  });

  it('keeps staff guards and no public wildcard', () => {
    expect(appRoute().canActivate).toContain(authGuard);
    expect((appRoute().canActivate?.length ?? 0)).toBeGreaterThanOrEqual(2);
    expect(publicRoute().component).toBe(PublicShell);
    expect(routes.filter((route: Route) => route.path === '**')).toHaveLength(1);
    expect(routes[routes.length - 1].path).toBe('**');
    expect(publicRoute().children?.some((route: Route) => route.path === '**')).toBe(false);
  });
});
