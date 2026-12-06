import type { Route } from '@angular/router';

import { routes } from './app.routes';
import { PublicShell } from './layout/public-shell/public-shell';
import { StaffShell } from './layout/staff-shell/staff-shell';
import { HomePlaceholder } from './features/shell/home-placeholder/home-placeholder';
import { OverviewPlaceholder } from './features/shell/overview-placeholder/overview-placeholder';
import { NotFoundPage } from './shared/pages/not-found-page/not-found-page';
import { ForbiddenPage } from './shared/pages/forbidden-page/forbidden-page';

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

function topRoute(path: string): Route | undefined {
  return routes.find((route) => route.path === path);
}

function childRoute(parent: Route, path: string): Route | undefined {
  return parent.children?.find((route) => route.path === path);
}

// Covers PLAYBOOK §6.1 M1 route skeleton, Module M1.
describe('app.routes (M1 skeleton)', () => {
  it('has exactly one top-level wildcard, declared last', () => {
    const wildcards = routes.filter((route) => route.path === '**');
    expect(wildcards).toHaveLength(1);
    expect(routes[routes.length - 1].path).toBe('**');
  });

  it('does not declare a wildcard inside the public shell', () => {
    const publicRoute = topRoute('');
    expect(publicRoute).toBeDefined();
    expect(publicRoute?.component).toBe(PublicShell);
    expect(publicRoute?.children?.some((route) => route.path === '**')).toBe(false);
  });

  it('resolves "/" to HomePlaceholder', async () => {
    const home = childRoute(topRoute('') as Route, '');
    expect(await resolveLoadComponent(home)).toBe(HomePlaceholder);
  });

  it('resolves "/forbidden" to ForbiddenPage', async () => {
    const forbidden = childRoute(topRoute('') as Route, 'forbidden');
    expect(await resolveLoadComponent(forbidden)).toBe(ForbiddenPage);
  });

  it('resolves "/app" to StaffShell with OverviewPlaceholder, not NotFoundPage', async () => {
    const appRoute = topRoute('app');
    expect(appRoute).toBeDefined();
    expect(appRoute?.component).toBe(StaffShell);

    const overview = childRoute(appRoute as Route, '');
    const resolved = await resolveLoadComponent(overview);
    expect(resolved).toBe(OverviewPlaceholder);
    expect(resolved).not.toBe(NotFoundPage);
  });

  it('declares the app route before the top-level wildcard', () => {
    const appIndex = routes.findIndex((route) => route.path === 'app');
    const wildcardIndex = routes.findIndex((route) => route.path === '**');

    expect(appIndex).toBeGreaterThanOrEqual(0);
    expect(wildcardIndex).toBeGreaterThan(appIndex);
  });

  it('resolves the top-level wildcard to NotFoundPage', async () => {
    const wildcard = topRoute('**');
    expect(await resolveLoadComponent(wildcard)).toBe(NotFoundPage);
  });
});
