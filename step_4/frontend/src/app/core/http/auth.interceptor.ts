import { HttpContextToken, HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, switchMap, throwError } from 'rxjs';

import { API_BASE_URL } from '@core/config/api-base-url.token';
import { RU } from '@core/i18n/ru';
import { ToastService } from '@core/services/toast.service';
import { AuthService } from '../auth/auth.service';
import { RefreshCoordinator } from '../auth/refresh-coordinator.service';
import { TokenStorage } from '../auth/token-storage.service';
import { parseProblemBody } from './problem-parser';

/** Marks a request that was already replayed after a token refresh (one retry max). */
export const AUTH_RETRY = new HttpContextToken<boolean>(() => false);

const AUTH_PATHS = ['/auth/login', '/auth/client/register', '/auth/refresh'];

function relativePath(url: string, baseUrl: string | null): string {
  if (baseUrl && url.startsWith(baseUrl)) {
    return url.slice(baseUrl.length) || '/';
  }
  const withoutOrigin = url.replace(/^[a-z][a-z\d+\-.]*:\/\/[^/]+/i, '');
  return withoutOrigin || '/';
}

function isAuthEndpoint(path: string): boolean {
  return AUTH_PATHS.some((candidate) => path === candidate || path.endsWith(candidate));
}

function isPublicGet(method: string, path: string): boolean {
  if (method !== 'GET') {
    return false;
  }
  return (
    path === '/inventory-types' ||
    path === '/stock-summary' ||
    path === '/spots' ||
    path.startsWith('/spots/')
  );
}

function withAuthorization(request: HttpRequest<unknown>, token: string | null): HttpRequest<unknown> {
  if (!token) {
    return request;
  }
  return request.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
}

/**
 * Adds the bearer token and performs a single refresh + retry for expired access tokens.
 *
 * Registered as the *inner* interceptor (`[errorInterceptor, authInterceptor]`) so it
 * receives raw `HttpErrorResponse` values; `errorInterceptor` normalizes the final
 * error afterwards.
 */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const baseUrl = inject(API_BASE_URL, { optional: true });
  const tokens = inject(TokenStorage);
  const coordinator = inject(RefreshCoordinator);
  const auth = inject(AuthService);
  const router = inject(Router);
  const toast = inject(ToastService);

  const path = relativePath(request.url, baseUrl ?? null);
  const isAuth = isAuthEndpoint(path);
  const outgoing =
    isAuth || isPublicGet(request.method, path)
      ? request
      : withAuthorization(request, tokens.accessToken());

  const expireSession = (): void => {
    auth.clearSession();
    toast.error(RU.messages.sessionExpired);
    void router.navigate(['/login'], { queryParams: { returnUrl: router.url } });
  };

  return next(outgoing).pipe(
    catchError((error: unknown) => {
      if (!(error instanceof HttpErrorResponse) || error.status !== 401) {
        return throwError(() => error);
      }
      if (isAuth) {
        return throwError(() => error);
      }
      if (request.context.get(AUTH_RETRY)) {
        expireSession();
        return throwError(() => error);
      }

      const problem = parseProblemBody(error.error, error.status);
      if (problem.code !== 'TOKEN_EXPIRED') {
        expireSession();
        return throwError(() => error);
      }

      return coordinator.refresh().pipe(
        catchError((refreshError: unknown) => {
          expireSession();
          return throwError(() => refreshError);
        }),
        switchMap(() => {
          const retried = withAuthorization(
            request.clone({ context: request.context.set(AUTH_RETRY, true) }),
            tokens.accessToken(),
          );
          return next(retried).pipe(
            catchError((retryError: unknown) => {
              if (retryError instanceof HttpErrorResponse && retryError.status === 401) {
                expireSession();
              }
              return throwError(() => retryError);
            }),
          );
        }),
      );
    }),
  );
};
