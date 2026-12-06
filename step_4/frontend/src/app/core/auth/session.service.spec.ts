import { TestBed } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';

import { AuthApi } from '@api/auth.api';
import { NotificationPollingService } from '@core/services/notification-polling.service';
import { ToastService } from '@core/services/toast.service';
import { REFRESH_TOKEN_KEY, TokenStorage } from './token-storage.service';
import { SessionService } from './session.service';
import {
  employeeUserFixture,
  managerUserFixture,
  problem401Fixture,
  problemNetworkFixture,
  tokenResponseFixture,
} from '../../../testing/fixtures';

type AuthApiMock = {
  login: ReturnType<typeof vi.fn>;
  registerClient: ReturnType<typeof vi.fn>;
  refresh: ReturnType<typeof vi.fn>;
  logout: ReturnType<typeof vi.fn>;
  me: ReturnType<typeof vi.fn>;
};

function createAuthApiMock(): AuthApiMock {
  return {
    login: vi.fn(),
    registerClient: vi.fn(),
    refresh: vi.fn(),
    logout: vi.fn(),
    me: vi.fn(),
  };
}

// Covers FR-UI-AUTH-03/06, PLAYBOOK §4.4.2, Module M1.
describe('SessionService', () => {
  let authApi: AuthApiMock;
  let service: SessionService;
  let tokenStorage: TokenStorage;

  beforeEach(() => {
    localStorage.clear();
    authApi = createAuthApiMock();
    TestBed.configureTestingModule({
      providers: [
        SessionService,
        TokenStorage,
        { provide: AuthApi, useValue: authApi },
        { provide: NotificationPollingService, useValue: { stop: vi.fn() } },
        { provide: ToastService, useValue: { error: vi.fn(), success: vi.fn() } },
      ],
    });
    service = TestBed.inject(SessionService);
    tokenStorage = TestBed.inject(TokenStorage);
  });

  it('starts as unknown and unauthenticated', () => {
    expect(service.status()).toBe('unknown');
    expect(service.initialized()).toBe(false);
    expect(service.isAuthenticated()).toBe(false);
    expect(service.user()).toBeNull();
    expect(service.role()).toBeNull();
  });

  it('applyTokenResponse stores tokens and exposes the authenticated profile', () => {
    const response = tokenResponseFixture({ user: employeeUserFixture() });

    service.applyTokenResponse(response);

    expect(service.status()).toBe('authenticated');
    expect(service.initialized()).toBe(true);
    expect(service.isAuthenticated()).toBe(true);
    expect(service.user()).toEqual(response.user);
    expect(service.role()).toBe('EMPLOYEE');
    expect(service.isStaff()).toBe(true);
    expect(service.isManager()).toBe(false);
    expect(tokenStorage.accessToken()).toBe(response.accessToken);
    expect(localStorage.getItem(REFRESH_TOKEN_KEY)).toBe(response.refreshToken);
  });

  it('setUser updates the profile without touching tokens', () => {
    service.setUser(managerUserFixture());

    expect(service.user()?.role).toBe('MANAGER');
    expect(service.isManager()).toBe(true);
  });

  it('clear() returns to guest and removes persisted tokens', () => {
    service.applyTokenResponse(tokenResponseFixture());

    service.clear();

    expect(service.status()).toBe('guest');
    expect(service.user()).toBeNull();
    expect(service.isAuthenticated()).toBe(false);
    expect(tokenStorage.accessToken()).toBeNull();
    expect(localStorage.getItem(REFRESH_TOKEN_KEY)).toBeNull();
  });

  it('restore() without a refresh token becomes guest without calling the API', async () => {
    await service.restore();

    expect(service.status()).toBe('guest');
    expect(service.initialized()).toBe(true);
    expect(service.user()).toBeNull();
    expect(authApi.refresh).not.toHaveBeenCalled();
    expect(authApi.me).not.toHaveBeenCalled();
  });

  it('restore() is single-flight: two calls share one refresh and one me request', async () => {
    localStorage.setItem(REFRESH_TOKEN_KEY, 'refresh-1');
    const refreshSubject = new Subject<ReturnType<typeof tokenResponseFixture>>();
    const response = tokenResponseFixture({ user: employeeUserFixture() });
    authApi.refresh.mockReturnValue(refreshSubject.asObservable());
    authApi.me.mockReturnValue(of(response.user));

    const first = service.restore();
    const second = service.restore();

    expect(service.status()).toBe('restoring');
    expect(authApi.refresh).toHaveBeenCalledTimes(1);
    expect(authApi.refresh).toHaveBeenCalledWith({ refreshToken: 'refresh-1' });

    refreshSubject.next(response);
    refreshSubject.complete();
    await Promise.all([first, second]);

    expect(service.status()).toBe('authenticated');
    expect(service.user()).toEqual(response.user);
    expect(authApi.me).toHaveBeenCalledTimes(1);
  });

  it('restore() with a rejected refresh becomes guest and clears the session', async () => {
    localStorage.setItem(REFRESH_TOKEN_KEY, 'refresh-1');
    authApi.refresh.mockReturnValue(throwError(() => problem401Fixture('REFRESH_TOKEN_INVALID')));

    await service.restore();

    expect(service.status()).toBe('guest');
    expect(service.user()).toBeNull();
    expect(service.isAuthenticated()).toBe(false);
    expect(localStorage.getItem(REFRESH_TOKEN_KEY)).toBeNull();
    expect(authApi.me).not.toHaveBeenCalled();
  });

  it('restore() with a network error becomes guest without crashing', async () => {
    localStorage.setItem(REFRESH_TOKEN_KEY, 'refresh-1');
    authApi.refresh.mockReturnValue(throwError(() => problemNetworkFixture()));

    await service.restore();

    expect(service.status()).toBe('guest');
    expect(service.user()).toBeNull();
    expect(service.isAuthenticated()).toBe(false);
  });

  it('restore() clears the session when refresh succeeds but me() fails with 401', async () => {
    localStorage.setItem(REFRESH_TOKEN_KEY, 'refresh-1');
    authApi.refresh.mockReturnValue(of(tokenResponseFixture()));
    authApi.me.mockReturnValue(throwError(() => problem401Fixture()));

    await service.restore();

    expect(service.status()).toBe('guest');
    expect(service.user()).toBeNull();
  });
});
