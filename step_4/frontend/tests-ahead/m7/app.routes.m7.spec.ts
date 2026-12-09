import type { Route } from '@angular/router';

import { authGuard } from '@core/auth/auth.guard';
import { routes } from './app.routes';
import { StaffShell } from './layout/staff-shell/staff-shell';
import { RepairsListPage } from './features/staff/repairs/repairs-list-page';
import { RepairDetailPage } from './features/staff/repairs/repair-detail-page';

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

function child(path: string): Route | undefined {
  return appRoute().children?.find((route: Route) => route.path === path);
}

describe('app.routes (M7 additions)', () => {
  it('adds /app/repairs and /app/repairs/:id under StaffShell', async () => {
    expect(appRoute().component).toBe(StaffShell);
    expect(await resolveLoadComponent(child('repairs'))).toBe(RepairsListPage);
    expect(await resolveLoadComponent(child('repairs/:id'))).toBe(RepairDetailPage);
  });

  it('declares repairs before repairs/:id', () => {
    const children = appRoute().children ?? [];
    const list = children.findIndex((route: Route) => route.path === 'repairs');
    const detail = children.findIndex((route: Route) => route.path === 'repairs/:id');
    expect(list).toBeGreaterThanOrEqual(0);
    expect(detail).toBeGreaterThan(list);
  });

  it('keeps staff guards and no public wildcard', () => {
    expect(appRoute().canActivate).toContain(authGuard);
    expect((appRoute().canActivate?.length ?? 0)).toBeGreaterThanOrEqual(2);
    const publicRoute = routes.find((route: Route) => route.path === '');
    expect(publicRoute?.children?.some((route: Route) => route.path === '**')).toBe(false);
  });
});
