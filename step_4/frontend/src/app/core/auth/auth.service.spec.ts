import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { firstValueFrom, of, throwError } from 'rxjs';

import { AuthApi } from '@api/auth.api';
import { AuthService } from './auth.service';
import { SessionService } from './session.service';
import { TokenStorage } from './token-storage.service';
import { RefreshCoordinator } from './refresh-coordinator.service';
import { NotificationPollingService } from '@core/services/notification-polling.service';
import { ToastService } from '@core/services/toast.service';
import {
  employeeTokenFixture,
  managerUserFixture,
  problem401Fixture,
  tokenResponseFixture,
} from '../../../testing/fixtures';

function authApiMock() {
  return {
    login: vi.fn(),
    registerClient: vi.fn(),
    refresh: vi.fn(),
    logout: vi.fn(),
    me: vi.fn(),
  };
}

function sessionMock() {
  return {
    applyTokenResponse: vi.fn(),
    setUser: vi.fn(),
    clear: vi.fn(),
    restore: vi.fn(),
  };
}

function tokenStorageMock() {
  return {
    accessToken: () => null,
    readRefreshToken: vi.fn<() => string | null>(() => 'refresh-1'),
    writeRefreshToken: vi.fn(),
    writeAccessToken: vi.fn(),
    clear: vi.fn(),
  };
}

function pollingMock() {
  return {
    unreadCount: () => 0,
    start: vi.fn(),
    stop: vi.fn(),
    refreshNow: vi.fn(),
    setCount: vi.fn(),
    decrement: vi.fn(),
  };
}

function toastMock() {
  return {
    success: vi.fn(),
    info: vi.fn(),
    warn: vi.fn(),
    error: vi.fn(),
  };
}

function awaitCompletion(observable: ReturnType<AuthService['logout']>): Promise<{ errored: boolean }> {
  return new Promise((resolve) => {
    let errored = false;
    observable.subscribe({
      next: () => undefined,
      error: () => {
        errored = true;
        resolve({ errored });
      },
      complete: () => resolve({ errored }),
    });
  });
}

// Covers FR-UI-AUTH-01/02/04/06, PLAYBOOK §4.4.3, Module M1.
describe('AuthService', () => {
  let service: AuthService;
  let api: ReturnType<typeof authApiMock>;
  let session: ReturnType<typeof sessionMock>;
  let tokens: ReturnType<typeof tokenStorageMock>;
  let polling: ReturnType<typeof pollingMock>;

  beforeEach(() => {
    localStorage.clear();
    api = authApiMock();
    session = sessionMock();
    tokens = tokenStorageMock();
    polling = pollingMock();

    TestBed.configureTestingModule({
      providers: [
        AuthService,
        { provide: AuthApi, useValue: api },
        { provide: SessionService, useValue: session },
        { provide: TokenStorage, useValue: tokens },
        { provide: RefreshCoordinator, useValue: { refresh: vi.fn(() => api.refresh({ refreshToken: 'refresh-1' })) } },
        { provide: NotificationPollingService, useValue: polling },
        { provide: ToastService, useValue: toastMock() },
        { provide: Router, useValue: { url: '/', navigate: vi.fn(), createUrlTree: vi.fn() } },
      ],
    });
    service = TestBed.inject(AuthService);
  });

  it('login() applies the token response and returns the user', async () => {
    const response = tokenResponseFixture();
    api.login.mockReturnValue(of(response));

    const user = await firstValueFrom(
      service.login({ email: 'client@demo.ru', password: 'Password1!' }),
    );

    expect(api.login).toHaveBeenCalledWith({
      email: 'client@demo.ru',
      password: 'Password1!',
    });
    expect(session.applyTokenResponse).toHaveBeenCalledWith(response);
    expect(user).toEqual(response.user);
  });

  it('registerClient() applies the token response and returns the user', async () => {
    const response = employeeTokenFixture();
    api.registerClient.mockReturnValue(of(response));

    const user = await firstValueFrom(
      service.registerClient({
        name: 'Пётр',
        email: 'cashier@demo.ru',
        password: 'Password1!',
      }),
    );

    expect(session.applyTokenResponse).toHaveBeenCalledWith(response);
    expect(user).toEqual(response.user);
  });

  it('logout() calls the API with the refresh token and always clears locally', async () => {
    api.logout.mockReturnValue(throwError(() => problem401Fixture()));

    const result = await awaitCompletion(service.logout());

    expect(result.errored).toBe(false);
    expect(api.logout).toHaveBeenCalledWith({ refreshToken: 'refresh-1' });
    expect(session.clear).toHaveBeenCalled();
    expect(tokens.clear).toHaveBeenCalled();
    expect(polling.stop).toHaveBeenCalled();
  });

  it('logout() completes without a refresh token and still clears locally', async () => {
    tokens.readRefreshToken.mockReturnValue(null);

    const result = await awaitCompletion(service.logout());

    expect(result.errored).toBe(false);
    expect(session.clear).toHaveBeenCalled();
    expect(tokens.clear).toHaveBeenCalled();
    expect(polling.stop).toHaveBeenCalled();
  });

  it('homeFor() maps roles to the documented landing routes', () => {
    expect(service.homeFor('CLIENT')).toBe('/search');
    expect(service.homeFor('EMPLOYEE')).toBe('/app');
    expect(service.homeFor('MANAGER')).toBe('/app');
    expect(service.homeFor(null)).toBe('/');
  });

  it('refresh() delegates to /auth/refresh with the persisted refresh token', async () => {
    const response = tokenResponseFixture();
    api.refresh.mockReturnValue(of(response));

    const result = await firstValueFrom(service.refresh());

    expect(api.refresh).toHaveBeenCalledWith({ refreshToken: 'refresh-1' });
    expect(result).toEqual(response);
  });

  it('me() delegates to /auth/me', async () => {
    api.me.mockReturnValue(of(managerUserFixture()));

    const user = await firstValueFrom(service.me());

    expect(user).toEqual(managerUserFixture());
  });

  it('restoreSession() delegates to SessionService.restore()', async () => {
    session.restore.mockResolvedValue(undefined);

    await service.restoreSession();

    expect(session.restore).toHaveBeenCalledTimes(1);
  });

  it('clearSession() clears the session, tokens, and polling', () => {
    service.clearSession();

    expect(session.clear).toHaveBeenCalled();
    expect(tokens.clear).toHaveBeenCalled();
    expect(polling.stop).toHaveBeenCalled();
  });
});
