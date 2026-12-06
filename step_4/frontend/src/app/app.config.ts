import {
  ApplicationConfig,
  LOCALE_ID,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { TitleStrategy, provideRouter, withComponentInputBinding, withInMemoryScrolling, withRouterConfig } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { providePrimeNG } from 'primeng/config';

import { API_BASE_URL } from './core/config/api-base-url.token';
import { RuntimeConfigService } from './core/config/runtime-config.service';
import { authInterceptor } from './core/http/auth.interceptor';
import { errorInterceptor } from './core/http/error.interceptor';
import { PRIME_RU } from './core/i18n/prime-ru';
import { GpPreset } from './shared/theme/gp-preset';
import { GpTitleStrategy } from './app.title-strategy';
import { routes } from './app.routes';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(
      routes,
      withComponentInputBinding(),
      withInMemoryScrolling({
        scrollPositionRestoration: 'top',
        anchorScrolling: 'enabled',
      }),
      withRouterConfig({ onSameUrlNavigation: 'ignore' }),
    ),
    provideHttpClient(withInterceptors([errorInterceptor, authInterceptor])),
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
    provideAppInitializer(() => inject(RuntimeConfigService).load()),
    {
      provide: API_BASE_URL,
      useFactory: (config: RuntimeConfigService) => config.apiBaseUrl(),
      deps: [RuntimeConfigService],
    },
    { provide: LOCALE_ID, useValue: 'ru-RU' },
    MessageService,
    ConfirmationService,
    { provide: TitleStrategy, useClass: GpTitleStrategy },
  ],
};
