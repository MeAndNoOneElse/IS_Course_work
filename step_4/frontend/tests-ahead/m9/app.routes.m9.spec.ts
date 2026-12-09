import type { Route } from '@angular/router';

import { authGuard } from '@core/auth/auth.guard';
import { routes } from './app.routes';
import { StaffShell } from './layout/staff-shell/staff-shell';
import { NotificationsPage } from './features/staff/notifications/notifications-page';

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

function appRoute(): Route {
  const route = routes.find((candidate: Route) => candidate.path === 'app');
  if (!route) {
    throw new Error('App route not found');
  }
  return route;
}

describe('app.routes (M9 additions)', () => {
  it('adds /app/notifications under StaffShell', async () => {
    expect(appRoute().component).toBe(StaffShell);
    const route = appRoute().children?.find((item: Route) => item.path === 'notifications');
    expect(await resolveLoadComponent(route)).toBe(NotificationsPage);
  });

  it('keeps staff guards and no public wildcard', () => {
    expect(appRoute().canActivate).toContain(authGuard);
    expect((appRoute().canActivate?.length ?? 0)).toBeGreaterThanOrEqual(2);
    const publicRoute = routes.find((route: Route) => route.path === '');
    expect(publicRoute?.children?.some((route: Route) => route.path === '**')).toBe(false);
  });
});
