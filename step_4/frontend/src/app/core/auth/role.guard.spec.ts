import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, UrlTree } from '@angular/router';

import type { Role } from '@models/enums';
import type { User } from '@models/auth.model';
import { AuthService } from './auth.service';
import { SessionService } from './session.service';
import { roleGuard } from './role.guard';
import { runGuard, urlTree } from '../../../testing/router-harness';
import {
  clientUserFixture,
  employeeUserFixture,
  managerUserFixture,
} from '../../../testing/fixtures';

function sessionMock() {
  return {
    isAuthenticated: signal(false),
    role: signal<Role | null>(null),
    user: signal<User | null>(null),
  };
}

function authServiceMock() {
  return {
    restoreSession: vi.fn<() => Promise<void>>(),
    homeFor: vi.fn(() => '/'),
    clearSession: vi.fn(),
  };
}

function setRole(
  session: ReturnType<typeof sessionMock>,
  role: Role | null,
): void {
  session.role.set(role);
  session.isAuthenticated.set(role !== null);
  if (role === 'CLIENT') {
    session.user.set(clientUserFixture());
  } else if (role === 'EMPLOYEE') {
    session.user.set(employeeUserFixture());
  } else if (role === 'MANAGER') {
    session.user.set(managerUserFixture());
  } else {
    session.user.set(null);
  }
}

// Covers FR-UI-AUTH-06, PLAYBOOK §4.6 roleGuard algorithm, Module M1.
describe('roleGuard', () => {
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

  it('allows a CLIENT on a CLIENT route', async () => {
    setRole(session, 'CLIENT');

    const result = await runGuard(roleGuard(['CLIENT']), { url: '/my/bookings' });

    expect(result).toBe(true);
  });

  it('allows EMPLOYEE and MANAGER on a staff route', async () => {
    setRole(session, 'EMPLOYEE');
    await expect(runGuard(roleGuard(['EMPLOYEE', 'MANAGER']), { url: '/app/inventory' })).resolves.toBe(
      true,
    );

    setRole(session, 'MANAGER');
    await expect(runGuard(roleGuard(['EMPLOYEE', 'MANAGER']), { url: '/app/inventory' })).resolves.toBe(
      true,
    );
  });

  it('redirects a CLIENT from a staff route to /my/bookings', async () => {
    setRole(session, 'CLIENT');

    const result = await runGuard(roleGuard(['EMPLOYEE', 'MANAGER']), { url: '/app' });

    expect(result instanceof UrlTree).toBe(true);
    expect((result as UrlTree).toString()).toBe(urlTree(['/my/bookings']).toString());
  });

  it('redirects EMPLOYEE/MANAGER from a client route to /app', async () => {
    setRole(session, 'EMPLOYEE');

    const employeeResult = await runGuard(roleGuard(['CLIENT']), { url: '/my/bookings' });

    expect((employeeResult as UrlTree).toString()).toBe(urlTree(['/app']).toString());

    setRole(session, 'MANAGER');
    const managerResult = await runGuard(roleGuard(['CLIENT']), { url: '/my/rents' });

    expect((managerResult as UrlTree).toString()).toBe(urlTree(['/app']).toString());
  });

  it('redirects an EMPLOYEE from a manager-only route to /forbidden', async () => {
    setRole(session, 'EMPLOYEE');

    const result = await runGuard(roleGuard(['MANAGER']), { url: '/app/analytics' });

    expect(result instanceof UrlTree).toBe(true);
    expect((result as UrlTree).toString()).toBe(urlTree(['/forbidden']).toString());
  });

  it('redirects an unauthenticated visitor to /login with returnUrl', async () => {
    setRole(session, null);

    const result = await runGuard(roleGuard(['MANAGER']), { url: '/app/analytics' });

    expect(result instanceof UrlTree).toBe(true);
    expect((result as UrlTree).toString()).toBe(
      urlTree(['/login'], { queryParams: { returnUrl: '/app/analytics' } }).toString(),
    );
  });

  it('waits for restoreSession before applying role rules', async () => {
    let release!: () => void;
    auth.restoreSession.mockReturnValue(
      new Promise<void>((resolve) => {
        release = resolve;
      }),
    );
    setRole(session, null);

    const resultPromise = runGuard(roleGuard(['CLIENT']), { url: '/my/bookings' });
    let settled = false;
    void resultPromise.then(() => {
      settled = true;
    });

    await Promise.resolve();
    expect(settled).toBe(false);

    setRole(session, 'CLIENT');
    release();

    await expect(resultPromise).resolves.toBe(true);
  });
});
