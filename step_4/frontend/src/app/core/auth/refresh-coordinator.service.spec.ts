import { TestBed } from '@angular/core/testing';
import { firstValueFrom, of, Subject, throwError } from 'rxjs';

import { AuthApi } from '@api/auth.api';
import { NotificationPollingService } from '@core/services/notification-polling.service';
import { AuthService } from './auth.service';
import { RefreshCoordinator } from './refresh-coordinator.service';
import { SessionService } from './session.service';
import { TokenStorage } from './token-storage.service';
import { problem401Fixture, tokenResponseFixture } from '../../../testing/fixtures';

function authApiMock() {
  return {
    refresh: vi.fn(),
    login: vi.fn(),
    registerClient: vi.fn(),
    logout: vi.fn(),
    me: vi.fn(),
  };
}

function tokenStorageMock() {
  return {
    accessToken: () => null,
    readRefreshToken: vi.fn<() => string | null>(() => 'refresh-1'),
    writeRefreshToken: vi.fn(),
    writeAccessToken: vi.fn(),
    clear: vi.fn<() => void>(),
  };
}

// Covers PLAYBOOK §4.4.4 (single-flight refresh), Module M1.
describe('RefreshCoordinator', () => {
  let coordinator: RefreshCoordinator;
  let api: ReturnType<typeof authApiMock>;
  let tokens: ReturnType<typeof tokenStorageMock>;
  let session: { applyTokenResponse: ReturnType<typeof vi.fn>; clear: () => void };

  beforeEach(() => {
    api = authApiMock();
    tokens = tokenStorageMock();
    session = { applyTokenResponse: vi.fn(), clear: vi.fn() };

    TestBed.configureTestingModule({
      providers: [
        RefreshCoordinator,
        { provide: AuthApi, useValue: api },
        { provide: TokenStorage, useValue: tokens },
        { provide: SessionService, useValue: session },
        {
          provide: AuthService,
          useValue: {
            refresh: vi.fn(() => api.refresh({ refreshToken: 'refresh-1' })),
            clearSession: vi.fn(() => {
              session.clear();
              tokens.clear();
            }),
          },
        },
        { provide: NotificationPollingService, useValue: { stop: vi.fn() } },
      ],
    });
    coordinator = TestBed.inject(RefreshCoordinator);
  });

  it('refreshes with the persisted refresh token and applies the new pair', async () => {
    const response = tokenResponseFixture();
    api.refresh.mockReturnValue(of(response));

    const result = await firstValueFrom(coordinator.refresh());

    expect(result).toEqual(response);
    expect(api.refresh).toHaveBeenCalledWith({ refreshToken: 'refresh-1' });
    expect(tokens.writeAccessToken).toHaveBeenCalledWith(response.accessToken);
    expect(tokens.writeRefreshToken).toHaveBeenCalledWith(response.refreshToken);
    expect(session.applyTokenResponse).toHaveBeenCalledWith(response);
  });

  it('shares one in-flight refresh between parallel callers', async () => {
    const subject = new Subject<ReturnType<typeof tokenResponseFixture>>();
    const response = tokenResponseFixture();
    api.refresh.mockReturnValue(subject.asObservable());

    const first = firstValueFrom(coordinator.refresh());
    const second = firstValueFrom(coordinator.refresh());

    expect(api.refresh).toHaveBeenCalledTimes(1);

    subject.next(response);
    subject.complete();

    await expect(first).resolves.toEqual(response);
    await expect(second).resolves.toEqual(response);
  });

  it('clears the session and rethrows ApiProblem on failure', async () => {
    const problem = problem401Fixture('REFRESH_TOKEN_INVALID');
    api.refresh.mockReturnValue(throwError(() => problem));

    await expect(firstValueFrom(coordinator.refresh())).rejects.toBe(problem);

    expect(session.clear).toHaveBeenCalled();
    expect(tokens.clear).toHaveBeenCalled();
    expect(session.applyTokenResponse).not.toHaveBeenCalled();
  });

  it('resets the in-flight state so a later 401 can refresh again', async () => {
    const problem = problem401Fixture('REFRESH_TOKEN_INVALID');
    const response = tokenResponseFixture();
    api.refresh.mockReturnValueOnce(throwError(() => problem)).mockReturnValueOnce(of(response));

    await expect(firstValueFrom(coordinator.refresh())).rejects.toBe(problem);
    await expect(firstValueFrom(coordinator.refresh())).resolves.toEqual(response);

    expect(api.refresh).toHaveBeenCalledTimes(2);
  });
});
