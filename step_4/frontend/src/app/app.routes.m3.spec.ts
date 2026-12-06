import type { Route } from '@angular/router';

import { routes } from './app.routes';
import { PublicShell } from './layout/public-shell/public-shell';
import { StaffShell } from './layout/staff-shell/staff-shell';
import { LandingPage } from './features/public/landing/landing-page';
import { SpotListPage } from './features/public/spots/spot-list-page';
import { SpotDetailPage } from './features/public/spots/spot-detail-page';
import { TypeListPage } from './features/public/types/type-list-page';
import { SearchPage } from './features/public/search/search-page';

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

function publicChild(path: string): Route | undefined {
  return publicRoute().children?.find((route: Route) => route.path === path);
}

function topRoute(path: string): Route | undefined {
  return routes.find((route: Route) => route.path === path);
}

// Covers FR-UI-CAT-01..05 / FR-UI-SRCH-01..03 routes, PLAYBOOK §6.1/§8 M3, Module M3.
describe('app.routes (M3 additions)', () => {
  it('replaces "/" with LandingPage under PublicShell', async () => {
    const home = publicChild('');
    expect(publicRoute().component).toBe(PublicShell);
    expect(await resolveLoadComponent(home)).toBe(LandingPage);
  });

  it('adds /spots, /spots/:id, /types, /search without guards (public)', async () => {
    const spots = publicChild('spots');
    const spotDetail = publicChild('spots/:id');
    const types = publicChild('types');
    const search = publicChild('search');

    expect(await resolveLoadComponent(spots)).toBe(SpotListPage);
    expect(await resolveLoadComponent(spotDetail)).toBe(SpotDetailPage);
    expect(await resolveLoadComponent(types)).toBe(TypeListPage);
    expect(await resolveLoadComponent(search)).toBe(SearchPage);

    expect(spots?.canActivate ?? []).toHaveLength(0);
    expect(spotDetail?.canActivate ?? []).toHaveLength(0);
    expect(types?.canActivate ?? []).toHaveLength(0);
    expect(search?.canActivate ?? []).toHaveLength(0);
  });

  it('declares /spots before /spots/:id', () => {
    const children = publicRoute().children ?? [];
    const listIndex = children.findIndex((route: Route) => route.path === 'spots');
    const detailIndex = children.findIndex((route: Route) => route.path === 'spots/:id');

    expect(listIndex).toBeGreaterThanOrEqual(0);
    expect(detailIndex).toBeGreaterThan(listIndex);
  });

  it('keeps /app on StaffShell and the public wildcard absent', () => {
    const appRoute = topRoute('app');
    expect(appRoute?.component).toBe(StaffShell);

    const wildcards = routes.filter((route: Route) => route.path === '**');
    expect(wildcards).toHaveLength(1);
    expect(routes[routes.length - 1].path).toBe('**');
    expect(publicRoute().children?.some((route: Route) => route.path === '**')).toBe(false);
  });
});
