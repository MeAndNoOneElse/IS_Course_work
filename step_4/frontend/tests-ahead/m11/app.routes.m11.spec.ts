import type { Route } from '@angular/router';

import { authGuard } from '@core/auth/auth.guard';
import { routes } from './app.routes';
import { EmployeesPage } from './features/staff/admin/employees-page';
import { SpotsPage } from './features/staff/admin/spots-page';
import { TypesPage } from './features/staff/admin/types-page';
import { RepairCentersPage } from './features/staff/admin/repair-centers-page';

async function resolve(route: Route | undefined): Promise<unknown> {
  if (!route?.loadComponent) throw new Error('no loadComponent');
  const loaded = await route.loadComponent();
  return loaded && typeof loaded === 'object' && 'default' in loaded
    ? (loaded as { default: unknown }).default
    : loaded;
}

function appRoute(): Route {
  const route = routes.find((item: Route) => item.path === 'app');
  if (!route) throw new Error('app route missing');
  return route;
}

function child(path: string): Route | undefined {
  return appRoute().children?.find((item: Route) => item.path === path);
}

describe('app.routes (M11 additions)', () => {
  it('adds admin routes', async () => {
    expect(await resolve(child('admin/employees'))).toBe(EmployeesPage);
    expect(await resolve(child('admin/spots'))).toBe(SpotsPage);
    expect(await resolve(child('admin/types'))).toBe(TypesPage);
    expect(await resolve(child('admin/repair-centers'))).toBe(RepairCentersPage);
  });

  it('keeps staff guards/no public wildcard', () => {
    expect(appRoute().canActivate).toContain(authGuard);
    const publicRoute = routes.find((item: Route) => item.path === '');
    expect(publicRoute?.children?.some((item: Route) => item.path === '**')).toBe(false);
  });
});
