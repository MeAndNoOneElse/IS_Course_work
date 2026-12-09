/**
 * Helpers for functional route guards and router-driven component specs.
 */
import { EnvironmentProviders } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  CanActivateFn,
  convertToParamMap,
  GuardResult,
  NavigationExtras,
  provideRouter,
  Router,
  RouterStateSnapshot,
  Routes,
  UrlTree,
} from '@angular/router';
import { ComponentFixture } from '@angular/core/testing';
import { firstValueFrom, isObservable } from 'rxjs';

export interface RunGuardOptions {
  url?: string;
  route?: ActivatedRouteSnapshot;
  state?: RouterStateSnapshot;
}

export function provideRouterHarness(routes: Routes = []): EnvironmentProviders {
  return provideRouter(routes);
}

export function routeSnapshot(overrides: Partial<ActivatedRouteSnapshot> = {}): ActivatedRouteSnapshot {
  const base = {
    url: [],
    params: {},
    queryParams: {},
    fragment: null,
    data: {},
    outlet: 'primary',
    component: null,
    routeConfig: null,
    root: null,
    parent: null,
    firstChild: null,
    children: [],
    pathFromRoot: [],
    paramMap: convertToParamMap({}),
    queryParamMap: convertToParamMap({}),
    title: undefined,
  };

  return { ...base, ...overrides } as unknown as ActivatedRouteSnapshot;
}

export function routerStateSnapshot(url: string): RouterStateSnapshot {
  return { url } as RouterStateSnapshot;
}

/**
 * Runs a functional guard in the TestBed injection context.
 *
 * The Router's `url` getter is spied so guards that build
 * `/login?returnUrl=<router.url>` produce deterministic UrlTrees.
 */
export async function runGuard(
  guard: CanActivateFn,
  options: RunGuardOptions = {},
): Promise<GuardResult> {
  const router = TestBed.inject(Router);
  const url = options.url ?? '/';
  vi.spyOn(router, 'url', 'get').mockReturnValue(url);

  const route = options.route ?? routeSnapshot();
  const state = options.state ?? routerStateSnapshot(url);
  const result = TestBed.runInInjectionContext(() => guard(route, state));

  if (isObservable(result)) {
    return firstValueFrom(result);
  }

  return Promise.resolve(result);
}

export function urlTree(
  commands: Parameters<Router['createUrlTree']>[0],
  extras?: NavigationExtras,
): UrlTree {
  return TestBed.inject(Router).createUrlTree(commands, extras);
}

export async function navigate(
  fixture: ComponentFixture<unknown>,
  url: string,
): Promise<boolean> {
  const router = TestBed.inject(Router);
  const navigated = await router.navigateByUrl(url);
  await fixture.whenStable();
  fixture.detectChanges();
  return navigated;
}

export function currentUrl(fixture: ComponentFixture<unknown>): string {
  void fixture;
  return TestBed.inject(Router).url;
}
