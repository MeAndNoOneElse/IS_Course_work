import type { Route } from '@angular/router';

import { authGuard } from '@core/auth/auth.guard';
import { routes } from './app.routes';
import { PublicShell } from './layout/public-shell/public-shell';
import { StaffShell } from './layout/staff-shell/staff-shell';
import { MyBookingsPage } from './features/client/bookings/my-bookings-page';
import { MyBookingDetailPage } from './features/client/bookings/my-booking-detail-page';
import { MyRentsPage } from './features/client/rents/my-rents-page';
import { MyRentDetailPage } from './features/client/rents/my-rent-detail-page';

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

function child(path: string): Route | undefined {
  return publicRoute().children?.find((route: Route) => route.path === path);
}

// Covers FR-UI-BKG-02..04 / FR-UI-CRNT-01..02 routes, PLAYBOOK §6.1/§8 M4, Module M4.
describe('app.routes (M4 additions)', () => {
  it('adds /my/bookings and /my/bookings/:id with authGuard + CLIENT role guard', async () => {
    const list = child('my/bookings');
    const detail = child('my/bookings/:id');

    expect(await resolveLoadComponent(list)).toBe(MyBookingsPage);
    expect(await resolveLoadComponent(detail)).toBe(MyBookingDetailPage);
    expect(list?.canActivate).toContain(authGuard);
    expect(detail?.canActivate).toContain(authGuard);
    expect((list?.canActivate?.length ?? 0)).toBeGreaterThanOrEqual(2);
    expect((detail?.canActivate?.length ?? 0)).toBeGreaterThanOrEqual(2);
  });

  it('adds /my/rents and /my/rents/:id with authGuard + CLIENT role guard', async () => {
    const list = child('my/rents');
    const detail = child('my/rents/:id');

    expect(await resolveLoadComponent(list)).toBe(MyRentsPage);
    expect(await resolveLoadComponent(detail)).toBe(MyRentDetailPage);
    expect(list?.canActivate).toContain(authGuard);
    expect(detail?.canActivate).toContain(authGuard);
    expect((list?.canActivate?.length ?? 0)).toBeGreaterThanOrEqual(2);
    expect((detail?.canActivate?.length ?? 0)).toBeGreaterThanOrEqual(2);
  });

  it('declares list routes before detail routes', () => {
    const children = publicRoute().children ?? [];
    const bookings = children.findIndex((route: Route) => route.path === 'my/bookings');
    const bookingDetail = children.findIndex((route: Route) => route.path === 'my/bookings/:id');
    const rents = children.findIndex((route: Route) => route.path === 'my/rents');
    const rentDetail = children.findIndex((route: Route) => route.path === 'my/rents/:id');

    expect(bookings).toBeGreaterThanOrEqual(0);
    expect(bookingDetail).toBeGreaterThan(bookings);
    expect(rents).toBeGreaterThanOrEqual(0);
    expect(rentDetail).toBeGreaterThan(rents);
  });

  it('keeps the public shell, StaffShell /app, and no public wildcard', () => {
    expect(publicRoute().component).toBe(PublicShell);
    expect(routes.find((route: Route) => route.path === 'app')?.component).toBe(StaffShell);
    expect(routes.filter((route: Route) => route.path === '**')).toHaveLength(1);
    expect(routes[routes.length - 1].path).toBe('**');
    expect(publicRoute().children?.some((route: Route) => route.path === '**')).toBe(false);
  });
});
