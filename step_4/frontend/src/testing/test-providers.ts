/**
 * Shared Angular TestBed providers for M1 specs.
 *
 * Usage:
 *   TestBed.configureTestingModule({
 *     imports: [ComponentUnderTest],
 *     providers: provideTestProviders([{ provide: ApiClient, useValue: mock }]),
 *   });
 */
import {
  EnvironmentProviders,
  LOCALE_ID,
  Provider,
  provideZonelessChangeDetection,
} from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, ROUTES, Router } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { providePrimeNG } from 'primeng/config';

import { PRIME_RU } from '@core/i18n/prime-ru';
import { GpPreset } from '@shared/theme/gp-preset';

export type TestProvider = Provider | EnvironmentProviders;

function isRouterProvider(provider: unknown): boolean {
  if (!provider || typeof provider !== 'object') {
    return false;
  }
  const candidate = provider as { provide?: unknown };
  return candidate.provide === Router || candidate.provide === ROUTES;
}

function overridesProvideRouter(overrides: TestProvider[]): boolean {
  return overrides.some((provider) => {
    if (!provider || typeof provider !== 'object') {
      return false;
    }
    const environment = provider as { ɵproviders?: unknown[] };
    if (Array.isArray(environment.ɵproviders)) {
      return environment.ɵproviders.some(isRouterProvider);
    }
    return isRouterProvider(provider);
  });
}

/**
 * Base providers for component/service specs.
 *
 * `overrides` are appended last, so callers can replace any base provider.
 * If an override already configures the Router (for example `provideRouter(routes)`),
 * the empty base router is omitted to avoid registering two router configurations.
 */
export function provideTestProviders(overrides: TestProvider[] = []): TestProvider[] {
  const routerProviders: TestProvider[] = overridesProvideRouter(overrides)
    ? []
    : [provideRouter([])];

  return [
    provideZonelessChangeDetection(),
    ...routerProviders,
    provideHttpClient(),
    provideHttpClientTesting(),
    providePrimeNG({
      theme: {
        preset: GpPreset,
        options: {
          darkModeSelector: false,
          cssLayer: { name: 'primeng', order: 'primeng app' },
        },
      },
      ripple: false,
      translation: PRIME_RU,
    }),
    MessageService,
    ConfirmationService,
    { provide: LOCALE_ID, useValue: 'ru-RU' },
    ...overrides,
  ];
}
