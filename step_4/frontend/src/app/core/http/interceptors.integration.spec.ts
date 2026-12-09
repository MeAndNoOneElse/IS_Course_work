import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { of, Subject, throwError } from 'rxjs';

import { AuthApi } from '@api/auth.api';
import { AuthService } from '@core/auth/auth.service';
import { RefreshCoordinator } from '@core/auth/refresh-coordinator.service';
import { SessionService } from '@core/auth/session.service';
import { TokenStorage } from '@core/auth/token-storage.service';
import { NotificationPollingService } from '@core/services/notification-polling.service';
import { ToastService } from '@core/services/toast.service';
import { authInterceptor } from '@core/http/auth.interceptor';
import { errorInterceptor } from '@core/http/error.interceptor';
import type { ApiProblem } from '@models/api.model';
import {
  problem401Fixture,
  tokenResponseFixture,
} from '../../../testing/fixtures';

const API = 'http://api.test/api';

function body(status: number, code: string, detail = 'detail'): Record<string, unknown> {
  return { status, code, detail, title: 'Error', errors: [] };
}

function flushProblem(
  controller: HttpTestingController,
  url: string,
  status: number,
  code: string,
) {
  const req = controller.expectOne(url);
  req.flush(body(status, code), {
    status,
    statusText: 'Error',
    headers: { 'Content-Type': 'application/problem+json' },
  });
  return req;
}

// O-01 combined interceptor order: error outer, auth inner. Module M2.
describe('errorInterceptor + authInterceptor integration', () => {
  let http: HttpClient;
  let controller: HttpTestingController;
  let access: ReturnType<typeof signal<string | null>>;
  let api: {
    refresh: ReturnType<typeof vi.fn>;
    login: ReturnType<typeof vi.fn>;
    registerClient: ReturnType<typeof vi.fn>;
    logout: ReturnType<typeof vi.fn>;
    me: ReturnType<typeof vi.fn>;
  };
  let authService: { clearSession: ReturnType<typeof vi.fn> };
  let router: { url: string; navigate: ReturnType<typeof vi.fn>; createUrlTree: ReturnType<typeof vi.fn> };
  let toast: { error: ReturnType<typeof vi.fn>; success: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    access = signal<string | null>('old-token');
    api = {
      refresh: vi.fn(),
      login: vi.fn(),
      registerClient: vi.fn(),
      logout: vi.fn(),
      me: vi.fn(),
    };
    authService = { clearSession: vi.fn() };
    router = {
      url: '/app/inventory',
      navigate: vi.fn().mockResolvedValue(true),
      createUrlTree: vi.fn(),
    };
    toast = { error: vi.fn(), success: vi.fn() };

    const tokens = {
      accessToken: access.asReadonly(),
      readRefreshToken: vi.fn(() => 'refresh-1'),
      writeAccessToken: vi.fn((value: string | null) => access.set(value)),
      writeRefreshToken: vi.fn(),
      clear: vi.fn(() => access.set(null)),
    };
    const session = {
      user: signal(null),
      status: signal('authenticated'),
      initialized: signal(true),
      isAuthenticated: signal(true),
      role: signal('CLIENT'),
      isStaff: signal(false),
      isManager: signal(false),
      applyTokenResponse: vi.fn((response: ReturnType<typeof tokenResponseFixture>) =>
        access.set(response.accessToken),
      ),
      setUser: vi.fn(),
      clear: vi.fn(() => access.set(null)),
      restore: vi.fn(),
    };
    const polling = {
      unreadCount: signal(0),
      start: vi.fn(),
      stop: vi.fn(),
      refreshNow: vi.fn(),
      setCount: vi.fn(),
      decrement: vi.fn(),
    };

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor, authInterceptor])),
        provideHttpClientTesting(),
        RefreshCoordinator,
        { provide: AuthApi, useValue: api },
        { provide: AuthService, useValue: authService },
        { provide: TokenStorage, useValue: tokens },
        { provide: SessionService, useValue: session },
        { provide: NotificationPollingService, useValue: polling },
        { provide: ToastService, useValue: toast },
        { provide: Router, useValue: router },
      ],
    });
    http = TestBed.inject(HttpClient);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('refreshes once on 401 TOKEN_EXPIRED and retries once with the new Bearer', async () => {
    api.refresh.mockReturnValue(of(tokenResponseFixture({ accessToken: 'new-token' })));
    let received: unknown;

    http.get(`${API}/inventory`).subscribe({ next: (value) => (received = value) });
    flushProblem(controller, `${API}/inventory`, 401, 'TOKEN_EXPIRED');
    await Promise.resolve();

    const retry = controller.expectOne(`${API}/inventory`);
    expect(retry.request.headers.get('Authorization')).toBe('Bearer new-token');
    retry.flush({ ok: true });

    expect(api.refresh).toHaveBeenCalledTimes(1);
    expect(received).toEqual({ ok: true });
  });

  it('shares one refresh between parallel 401 responses and retries both', async () => {
    const refreshSubject = new Subject<ReturnType<typeof tokenResponseFixture>>();
    api.refresh.mockReturnValue(refreshSubject.asObservable());

    http.get(`${API}/inventory`).subscribe();
    http.get(`${API}/rents`).subscribe();
    flushProblem(controller, `${API}/inventory`, 401, 'TOKEN_EXPIRED');
    flushProblem(controller, `${API}/rents`, 401, 'TOKEN_EXPIRED');

    expect(api.refresh).toHaveBeenCalledTimes(1);

    access.set('new-token');
    refreshSubject.next(tokenResponseFixture({ accessToken: 'new-token' }));
    refreshSubject.complete();
    await Promise.resolve();

    const inventoryRetry = controller.expectOne(`${API}/inventory`);
    const rentsRetry = controller.expectOne(`${API}/rents`);
    expect(inventoryRetry.request.headers.get('Authorization')).toBe('Bearer new-token');
    expect(rentsRetry.request.headers.get('Authorization')).toBe('Bearer new-token');
    inventoryRetry.flush({});
    rentsRetry.flush({});
  });

  it('clears the session, redirects to /login, toasts, and errors the original request on refresh failure', async () => {
    api.refresh.mockReturnValue(throwError(() => problem401Fixture('REFRESH_TOKEN_INVALID')));
    let error: unknown;

    http.get(`${API}/inventory`).subscribe({ error: (value) => (error = value) });
    flushProblem(controller, `${API}/inventory`, 401, 'TOKEN_EXPIRED');
    await Promise.resolve();

    expect(api.refresh).toHaveBeenCalledTimes(1);
    expect(authService.clearSession).toHaveBeenCalled();
    expect(router.navigate).toHaveBeenCalledWith(['/login'], {
      queryParams: { returnUrl: '/app/inventory' },
    });
    expect(toast.error).toHaveBeenCalled();
    expect(error).toBeTruthy();
  });

  it.each([
    [403, 'FORBIDDEN'],
    [404, 'NOT_FOUND'],
  ])('does not refresh on %s and normalizes to ApiProblem', (status, code) => {
    const captured: { problem?: ApiProblem } = {};

    http.get(`${API}/inventory`).subscribe({ error: (value) => (captured.problem = value as ApiProblem) });
    flushProblem(controller, `${API}/inventory`, status, code);

    expect(api.refresh).not.toHaveBeenCalled();
    expect(captured.problem?.status).toBe(status);
    expect(captured.problem?.code).toBe(code);
    expect(captured.problem?.errors).toEqual([]);
  });

  it('does not refresh again when the retried request already carries AUTH_RETRY', async () => {
    api.refresh.mockReturnValue(of(tokenResponseFixture({ accessToken: 'new-token' })));
    let error: unknown;

    http.get(`${API}/inventory`).subscribe({ error: (value) => (error = value) });
    flushProblem(controller, `${API}/inventory`, 401, 'TOKEN_EXPIRED');
    await Promise.resolve();

    const retry = controller.expectOne(`${API}/inventory`);
    expect(retry.request.headers.get('Authorization')).toBe('Bearer new-token');
    retry.flush(body(401, 'TOKEN_EXPIRED'), {
      status: 401,
      statusText: 'Unauthorized',
      headers: { 'Content-Type': 'application/problem+json' },
    });
    await Promise.resolve();

    expect(api.refresh).toHaveBeenCalledTimes(1);
    expect(authService.clearSession).toHaveBeenCalled();
    expect(router.navigate).toHaveBeenCalled();
    expect(error).toBeTruthy();
  });
});
