import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { of, Subject, throwError } from 'rxjs';

import { AuthApi } from '@api/auth.api';
import { API_BASE_URL } from '@core/config/api-base-url.token';
import type { TokenResponse } from '@models/auth.model';
import { AuthService } from '../auth/auth.service';
import { RefreshCoordinator } from '../auth/refresh-coordinator.service';
import { SessionService } from '../auth/session.service';
import { TokenStorage } from '../auth/token-storage.service';
import { ToastService } from '@core/services/toast.service';
import { NotificationPollingService } from '@core/services/notification-polling.service';
import { authInterceptor } from './auth.interceptor';
import { problemBody } from '../../../testing/http-testing';
import { problem401Fixture, tokenResponseFixture } from '../../../testing/fixtures';

const API = 'http://api.test/api';

function authApiMock() {
  return {
    refresh: vi.fn(),
    login: vi.fn(),
    registerClient: vi.fn(),
    logout: vi.fn(),
    me: vi.fn(),
  };
}

// Covers FR-UI-AUTH-03/06, PLAYBOOK §4.5.1, Module M1.
describe('authInterceptor', () => {
  let http: HttpClient;
  let controller: HttpTestingController;
  let access: ReturnType<typeof signal<string | null>>;
  let api: ReturnType<typeof authApiMock>;
  let router: { url: string; navigate: ReturnType<typeof vi.fn> };
  let authService: { clearSession: ReturnType<typeof vi.fn>; refresh: ReturnType<typeof vi.fn> };
  let toast: { error: ReturnType<typeof vi.fn>; success: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    access = signal<string | null>(null);
    api = authApiMock();
    router = { url: '/app/inventory', navigate: vi.fn().mockResolvedValue(true) };
    authService = {
      clearSession: vi.fn(),
      refresh: vi.fn(() => api.refresh({ refreshToken: 'refresh-1' })),
    };
    toast = { error: vi.fn(), success: vi.fn() };

    const tokens = {
      accessToken: access.asReadonly(),
      readRefreshToken: vi.fn<() => string | null>(() => 'refresh-1'),
      writeAccessToken: vi.fn((value: string | null) => access.set(value)),
      writeRefreshToken: vi.fn(),
      clear: vi.fn(() => access.set(null)),
    };

    const session = {
      isAuthenticated: signal(true),
      role: signal<'CLIENT' | 'EMPLOYEE' | 'MANAGER' | null>('CLIENT'),
      user: signal(null),
      applyTokenResponse: vi.fn((response: TokenResponse) => access.set(response.accessToken)),
      clear: vi.fn(() => access.set(null)),
    };

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        RefreshCoordinator,
        { provide: AuthApi, useValue: api },
        { provide: API_BASE_URL, useValue: API },
        { provide: TokenStorage, useValue: tokens },
        { provide: SessionService, useValue: session },
        { provide: AuthService, useValue: authService },
        { provide: ToastService, useValue: toast },
        { provide: NotificationPollingService, useValue: { stop: vi.fn() } },
        { provide: Router, useValue: router },
      ],
    });
    http = TestBed.inject(HttpClient);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    controller.verify();
  });

  it('adds Bearer to protected requests', () => {
    access.set('access-1');
    http.get(API + '/inventory').subscribe();

    const req = controller.expectOne(API + '/inventory');
    expect(req.request.headers.get('Authorization')).toBe('Bearer access-1');
    req.flush({});
  });

  it.each([
    API + '/spots',
    API + '/inventory-types',
    API + '/stock-summary',
    API + '/spots/1/availability?typeId=1&size=160&start=2026-12-10T10:00:00&end=2026-12-12T18:00:00',
    API + '/spots/1/sizes?typeId=1',
  ])('does not add Authorization to public GET %s', (url) => {
    access.set('access-1');
    http.get(url).subscribe();

    const req = controller.expectOne((request) => request.urlWithParams === url);
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush([]);
  });

  it.each([
    ['POST', API + '/spots'],
    ['PATCH', API + '/spots/1'],
    ['DELETE', API + '/spots/1'],
    ['POST', API + '/inventory-types'],
    ['PATCH', API + '/inventory-types/1'],
    ['DELETE', API + '/inventory-types/1'],
  ] as const)('adds Bearer to manager mutation %s %s', (method, url) => {
    access.set('manager-token');
    http.request(method, url, { body: method === 'DELETE' ? null : {} }).subscribe();

    const req = controller.expectOne(url);
    expect(req.request.headers.get('Authorization')).toBe('Bearer manager-token');
    req.flush({});
  });

  it('refreshes once on 401 TOKEN_EXPIRED and retries the original request once', async () => {
    access.set('old-token');
    api.refresh.mockReturnValue(of(tokenResponseFixture({ accessToken: 'new-token' })));
    let received: unknown;

    http.get(API + '/inventory').subscribe({
      next: (value) => (received = value),
      error: (value: unknown) => (received = value),
    });

    const first = controller.expectOne(API + '/inventory');
    first.flush(problemBody(problem401Fixture('TOKEN_EXPIRED')), {
      status: 401,
      statusText: 'Unauthorized',
      headers: { 'Content-Type': 'application/problem+json' },
    });

    await Promise.resolve();

    const retry = controller.expectOne(API + '/inventory');
    expect(retry.request.headers.get('Authorization')).toBe('Bearer new-token');
    retry.flush({ ok: true });

    expect(api.refresh).toHaveBeenCalledTimes(1);
    expect(received).toEqual({ ok: true });
  });

  it('shares one refresh between parallel 401 responses', async () => {
    access.set('old-token');
    const refreshSubject = new Subject<TokenResponse>();
    api.refresh.mockReturnValue(refreshSubject.asObservable());

    http.get(API + '/inventory').subscribe();
    http.get(API + '/rents').subscribe();

    const inventoryRequest = controller.expectOne(API + '/inventory');
    const rentsRequest = controller.expectOne(API + '/rents');

    inventoryRequest.flush(problemBody(problem401Fixture('TOKEN_EXPIRED')), {
      status: 401,
      statusText: 'Unauthorized',
      headers: { 'Content-Type': 'application/problem+json' },
    });
    rentsRequest.flush(problemBody(problem401Fixture('TOKEN_EXPIRED')), {
      status: 401,
      statusText: 'Unauthorized',
      headers: { 'Content-Type': 'application/problem+json' },
    });

    expect(api.refresh).toHaveBeenCalledTimes(1);

    access.set('new-token');
    refreshSubject.next(tokenResponseFixture({ accessToken: 'new-token' }));
    refreshSubject.complete();

    await Promise.resolve();

    const retriedInventory = controller.expectOne(API + '/inventory');
    const retriedRents = controller.expectOne(API + '/rents');

    expect(retriedInventory.request.headers.get('Authorization')).toBe('Bearer new-token');
    expect(retriedRents.request.headers.get('Authorization')).toBe('Bearer new-token');

    retriedInventory.flush({});
    retriedRents.flush({});
  });

  it('does not refresh a request that already carries the AUTH_RETRY flag', async () => {
    access.set('old-token');
    api.refresh.mockReturnValue(of(tokenResponseFixture({ accessToken: 'new-token' })));

    http.get(API + '/inventory').subscribe({ error: () => undefined });

    const first = controller.expectOne(API + '/inventory');
    first.flush(problemBody(problem401Fixture('TOKEN_EXPIRED')), {
      status: 401,
      statusText: 'Unauthorized',
      headers: { 'Content-Type': 'application/problem+json' },
    });

    await Promise.resolve();

    const retry = controller.expectOne(API + '/inventory');
    retry.flush(problemBody(problem401Fixture('TOKEN_EXPIRED')), {
      status: 401,
      statusText: 'Unauthorized',
      headers: { 'Content-Type': 'application/problem+json' },
    });

    await Promise.resolve();

    expect(api.refresh).toHaveBeenCalledTimes(1);
    expect(authService.clearSession).toHaveBeenCalled();
    expect(router.navigate).toHaveBeenCalledWith(['/login'], {
      queryParams: { returnUrl: '/app/inventory' },
    });
  });

  it('clears the session and navigates to login when refresh fails', async () => {
    access.set('old-token');
    api.refresh.mockReturnValue(throwError(() => problem401Fixture('REFRESH_TOKEN_INVALID')));

    http.get(API + '/inventory').subscribe({ error: () => undefined });

    const first = controller.expectOne(API + '/inventory');
    first.flush(problemBody(problem401Fixture('TOKEN_EXPIRED')), {
      status: 401,
      statusText: 'Unauthorized',
      headers: { 'Content-Type': 'application/problem+json' },
    });

    await Promise.resolve();

    expect(authService.clearSession).toHaveBeenCalled();
    expect(router.navigate).toHaveBeenCalledWith(['/login'], {
      queryParams: { returnUrl: '/app/inventory' },
    });
    expect(toast.error.mock.calls[0][0]).toContain('Сессия');
  });

  it('does not refresh on 401 from public auth endpoints', async () => {
    http.post(API + '/auth/login', { email: 'a', password: 'b' }).subscribe({ error: () => undefined });

    const req = controller.expectOne(API + '/auth/login');
    req.flush(problemBody(problem401Fixture('INVALID_CREDENTIALS')), {
      status: 401,
      statusText: 'Unauthorized',
      headers: { 'Content-Type': 'application/problem+json' },
    });

    expect(api.refresh).not.toHaveBeenCalled();
  });
});
