import type { Route } from '@angular/router';

import { authGuard } from '@core/auth/auth.guard';
import { guestGuard } from '@core/auth/guest.guard';
import { routes } from './app.routes';
import { PublicShell } from './layout/public-shell/public-shell';
import { StaffShell } from './layout/staff-shell/staff-shell';
import { LoginPage } from './features/auth/login-page/login-page';
import { RegisterPage } from './features/auth/register-page/register-page';
import { ProfilePage } from './features/auth/profile/profile-page';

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

// Covers FR-UI-AUTH-06, PLAYBOOK §6.1/§8 M2, Module M2.
describe('app.routes (M2 additions)', () => {
  it('adds /login and /register behind guestGuard', async () => {
    const login = publicChild('login');
    const register = publicChild('register');

    expect(login?.canActivate).toContain(guestGuard);
    expect(register?.canActivate).toContain(guestGuard);
    expect(await resolveLoadComponent(login)).toBe(LoginPage);
    expect(await resolveLoadComponent(register)).toBe(RegisterPage);
  });

  it('adds /profile behind authGuard', async () => {
    const profile = publicChild('profile');

    expect(profile?.canActivate).toContain(authGuard);
    expect(await resolveLoadComponent(profile)).toBe(ProfilePage);
  });

  it('keeps /app on StaffShell and attaches authGuard + roleGuard', () => {
    const appRoute = topRoute('app');

    expect(appRoute).toBeDefined();
    expect(appRoute?.component).toBe(StaffShell);
    expect(appRoute?.canActivate).toContain(authGuard);
    expect((appRoute?.canActivate?.length ?? 0)).toBeGreaterThanOrEqual(2);
  });

  it('keeps /app before the single top-level wildcard and has no public wildcard', () => {
    const wildcards = routes.filter((route: Route) => route.path === '**');
    expect(wildcards).toHaveLength(1);
    expect(routes[routes.length - 1].path).toBe('**');

    const appIndex = routes.findIndex((route: Route) => route.path === 'app');
    const wildcardIndex = routes.findIndex((route: Route) => route.path === '**');
    expect(appIndex).toBeGreaterThanOrEqual(0);
    expect(wildcardIndex).toBeGreaterThan(appIndex);

    expect(publicRoute().children?.some((route: Route) => route.path === '**')).toBe(false);
  });

  it('still renders the public shell for /profile and not NotFoundPage', async () => {
    const profile = publicChild('profile');
    const resolved = await resolveLoadComponent(profile);
    expect(resolved).toBe(ProfilePage);
    expect((resolved as { name?: string }).name).not.toBe('NotFoundPage');
  });
});
