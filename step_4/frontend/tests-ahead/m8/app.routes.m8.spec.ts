import type { Route } from '@angular/router';

import { authGuard } from '@core/auth/auth.guard';
import { routes } from './app.routes';
import { StaffShell } from './layout/staff-shell/staff-shell';
import { TransfersListPage } from './features/staff/transfers/transfers-list-page';
import { TransferDetailPage } from './features/staff/transfers/transfer-detail-page';
import { TransferCreatePage } from './features/staff/transfers/transfer-create-page';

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

describe('app.routes (M8 additions)', () => {
  it('adds transfers list/detail/create under StaffShell', async () => {
    expect(appRoute().component).toBe(StaffShell);
    expect(await resolveLoadComponent(child('transfers'))).toBe(TransfersListPage);
    expect(await resolveLoadComponent(child('transfers/:id'))).toBe(TransferDetailPage);
    expect(await resolveLoadComponent(child('transfers/new'))).toBe(TransferCreatePage);
  });

  it('declares transfers/new before transfers/:id', () => {
    const children = appRoute().children ?? [];
    const create = children.findIndex((route: Route) => route.path === 'transfers/new');
    const detail = children.findIndex((route: Route) => route.path === 'transfers/:id');
    expect(create).toBeGreaterThanOrEqual(0);
    expect(detail).toBeGreaterThan(create);
  });

  it('keeps staff guards and no public wildcard', () => {
    expect(appRoute().canActivate).toContain(authGuard);
    const publicRoute = routes.find((route: Route) => route.path === '');
    expect(publicRoute?.children?.some((route: Route) => route.path === '**')).toBe(false);
  });
});
