import type { Route } from '@angular/router';

import { authGuard } from '@core/auth/auth.guard';
import { routes } from './app.routes';
import { StaffShell } from './layout/staff-shell/staff-shell';
import { InventoryListPage } from './features/staff/inventory/inventory-list-page';
import { InventoryDetailPage } from './features/staff/inventory/inventory-detail-page';
import { InventoryAttentionPage } from './features/staff/inventory/inventory-attention-page';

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

function appChild(path: string): Route | undefined {
  return appRoute().children?.find((route: Route) => route.path === path);
}

describe('app.routes (M6 additions)', () => {
  it('adds inventory list/detail and attention routes under StaffShell', async () => {
    expect(appRoute().component).toBe(StaffShell);

    expect(await resolveLoadComponent(appChild('inventory'))).toBe(InventoryListPage);
    expect(await resolveLoadComponent(appChild('inventory/:id'))).toBe(InventoryDetailPage);
    expect(await resolveLoadComponent(appChild('inventory/attention'))).toBe(InventoryAttentionPage);
  });

  it('declares inventory/attention before inventory/:id', () => {
    const children = appRoute().children ?? [];
    const attention = children.findIndex((route: Route) => route.path === 'inventory/attention');
    const detail = children.findIndex((route: Route) => route.path === 'inventory/:id');

    expect(attention).toBeGreaterThanOrEqual(0);
    expect(detail).toBeGreaterThan(attention);
  });

  it('keeps staff guards and no public wildcard', () => {
    expect(appRoute().canActivate).toContain(authGuard);
    expect((appRoute().canActivate?.length ?? 0)).toBeGreaterThanOrEqual(2);
    const publicRoute = routes.find((route: Route) => route.path === '');
    expect(publicRoute?.children?.some((route: Route) => route.path === '**')).toBe(false);
  });
});
