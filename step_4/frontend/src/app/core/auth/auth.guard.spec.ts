import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, UrlTree } from '@angular/router';

import { AuthService } from './auth.service';
import { SessionService } from './session.service';
import { authGuard } from './auth.guard';
import { runGuard } from '../../../testing/router-harness';

function sessionMock() {
  return {
    isAuthenticated: signal(false),
    role: signal<'CLIENT' | 'EMPLOYEE' | 'MANAGER' | null>(null),
    user: signal(null),
  };
}

function authServiceMock() {
  return {
    restoreSession: vi.fn<() => Promise<void>>(),
    homeFor: vi.fn(() => '/'),
    clearSession: vi.fn(),
  };
}

// Covers FR-UI-AUTH-06, PLAYBOOK §4.6, Module M1.
describe('authGuard', () => {
  let session: ReturnType<typeof sessionMock>;
  let auth: ReturnType<typeof authServiceMock>;

  beforeEach(() => {
    session = sessionMock();
    auth = authServiceMock();
    auth.restoreSession.mockResolvedValue(undefined);

    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: SessionService, useValue: session },
        { provide: AuthService, useValue: auth },
      ],
    });
  });

  it('redirects an unauthenticated user to /login with returnUrl', async () => {
    session.isAuthenticated.set(false);

    const result = await runGuard(authGuard, { url: '/app/inventory' });

    expect(auth.restoreSession).toHaveBeenCalledTimes(1);
    expect(result instanceof UrlTree).toBe(true);
    const router = TestBed.inject(Router);
    const expected = router.createUrlTree(['/login'], {
      queryParams: { returnUrl: '/app/inventory' },
    });
    expect((result as UrlTree).toString()).toBe(expected.toString());
  });

  it('allows an authenticated user', async () => {
    session.isAuthenticated.set(true);

    const result = await runGuard(authGuard, { url: '/my/bookings' });

    expect(result).toBe(true);
  });

  it('waits for restoreSession before deciding (no route flicker)', async () => {
    let release!: () => void;
    auth.restoreSession.mockReturnValue(
      new Promise<void>((resolve) => {
        release = resolve;
      }),
    );
    session.isAuthenticated.set(false);

    const resultPromise = runGuard(authGuard, { url: '/app' });
    let settled = false;
    void resultPromise.then(() => {
      settled = true;
    });

    await Promise.resolve();
    expect(settled).toBe(false);

    session.isAuthenticated.set(true);
    release();

    await expect(resultPromise).resolves.toBe(true);
  });
});
