import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, UrlTree } from '@angular/router';

import type { Role } from '@models/enums';
import type { User } from '@models/auth.model';
import { AuthService } from './auth.service';
import { SessionService } from './session.service';
import { guestGuard } from './guest.guard';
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
    homeFor: vi.fn((role: Role | null) => {
      if (role === 'CLIENT') {
        return '/search';
      }
      if (role === 'EMPLOYEE' || role === 'MANAGER') {
        return '/app';
      }
      return '/';
    }),
    clearSession: vi.fn(),
  };
}

function setRole(session: ReturnType<typeof sessionMock>, role: Role | null): void {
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

// Covers FR-UI-AUTH-06, PLAYBOOK §4.6 guestGuard, Module M1.
describe('guestGuard', () => {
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

  it('allows an unauthenticated visitor', async () => {
    setRole(session, null);

    const result = await runGuard(guestGuard, { url: '/login' });

    expect(result).toBe(true);
  });

  it('redirects an authenticated CLIENT to /search', async () => {
    setRole(session, 'CLIENT');

    const result = await runGuard(guestGuard, { url: '/login' });

    expect(result instanceof UrlTree).toBe(true);
    expect((result as UrlTree).toString()).toBe(urlTree(['/search']).toString());
  });

  it('redirects authenticated staff to /app', async () => {
    setRole(session, 'EMPLOYEE');
    const employeeResult = await runGuard(guestGuard, { url: '/register' });
    expect((employeeResult as UrlTree).toString()).toBe(urlTree(['/app']).toString());

    setRole(session, 'MANAGER');
    const managerResult = await runGuard(guestGuard, { url: '/register' });
    expect((managerResult as UrlTree).toString()).toBe(urlTree(['/app']).toString());
  });

  it('waits for restoreSession before deciding', async () => {
    let release!: () => void;
    auth.restoreSession.mockReturnValue(
      new Promise<void>((resolve) => {
        release = resolve;
      }),
    );
    setRole(session, null);

    const resultPromise = runGuard(guestGuard, { url: '/login' });
    let settled = false;
    void resultPromise.then(() => {
      settled = true;
    });

    await Promise.resolve();
    expect(settled).toBe(false);

    setRole(session, 'CLIENT');
    release();

    await expect(resultPromise).resolves.toBeInstanceOf(UrlTree);
  });
});
