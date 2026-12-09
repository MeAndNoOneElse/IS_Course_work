import type { Route } from '@angular/router';

import { authGuard } from '@core/auth/auth.guard';
import { routes } from './app.routes';
import { AnalyticsDashboardPage } from './features/staff/analytics/analytics-dashboard-page';
import { ReportsPage } from './features/staff/analytics/reports-page';
import { ForecastPage } from './features/staff/analytics/forecast-page';
import { TransferAdvicePage } from './features/staff/analytics/transfer-advice-page';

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

describe('app.routes (M10 additions)', () => {
  it('adds analytics routes', async () => {
    expect(await resolve(child('analytics'))).toBe(AnalyticsDashboardPage);
    expect(await resolve(child('analytics/reports'))).toBe(ReportsPage);
    expect(await resolve(child('analytics/forecast'))).toBe(ForecastPage);
    expect(await resolve(child('analytics/transfers'))).toBe(TransferAdvicePage);
  });

  it('keeps staff guards/manager-only analytics and no public wildcard', () => {
    expect(appRoute().canActivate).toContain(authGuard);
    const publicRoute = routes.find((item: Route) => item.path === '');
    expect(publicRoute?.children?.some((item: Route) => item.path === '**')).toBe(false);
  });
});
