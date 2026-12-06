import { Component, computed, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';

import { AuthService } from '@core/auth/auth.service';
import { SessionService, type SessionStatus } from '@core/auth/session.service';
import { NotificationPollingService } from '@core/services/notification-polling.service';
import { ToastService } from '@core/services/toast.service';
import type { User } from '@models/auth.model';
import type { Role } from '@models/enums';
import { PublicShell } from './public-shell';
import { provideTestProviders } from '../../../testing/test-providers';
import { clientUserFixture, employeeUserFixture } from '../../../testing/fixtures';

@Component({ standalone: true, template: '' })
class DummyPage {}

const routes = [
  { path: '', component: DummyPage, pathMatch: 'full' as const },
  { path: 'search', component: DummyPage },
  { path: 'login', component: DummyPage },
  { path: 'register', component: DummyPage },
  { path: 'app', component: DummyPage },
  { path: 'my/bookings', component: DummyPage },
  { path: 'my/rents', component: DummyPage },
];

class SessionMock {
  readonly user = signal<User | null>(null);
  readonly status = signal<SessionStatus>('guest');
  readonly initialized = signal(true);
  readonly isAuthenticated = computed(() => this.user() !== null);
  readonly role = computed<Role | null>(() => this.user()?.role ?? null);
  readonly isStaff = computed(() => {
    const role = this.role();
    return role === 'EMPLOYEE' || role === 'MANAGER';
  });
  readonly isManager = computed(() => this.role() === 'MANAGER');
  applyTokenResponse = vi.fn();
  setUser = vi.fn();
  clear = vi.fn();
  restore = vi.fn();
}

function authMock() {
  return {
    homeFor: vi.fn(() => '/'),
    logout: vi.fn(),
    clearSession: vi.fn(),
    restoreSession: vi.fn(),
  };
}

function pollingMock() {
  return {
    unreadCount: signal(0),
    start: vi.fn(),
    stop: vi.fn(),
    refreshNow: vi.fn(),
    setCount: vi.fn(),
    decrement: vi.fn(),
  };
}

function findAnchor(root: HTMLElement, text: string): HTMLAnchorElement | undefined {
  return (Array.from(root.querySelectorAll('a')) as HTMLAnchorElement[]).find((anchor) =>
    (anchor.textContent ?? '').trim().includes(text),
  );
}

function isActive(anchor: HTMLAnchorElement | undefined): boolean {
  if (!anchor) {
    return false;
  }
  return (
    anchor.getAttribute('aria-current') === 'page' ||
    anchor.classList.contains('active') ||
    anchor.classList.contains('gp-active')
  );
}

// Covers FR-UI-SHELL-01, PLAYBOOK §5.5 (PublicShell), Module M1.
describe('PublicShell', () => {
  function create(user: User | null): ComponentFixture<PublicShell> {
    const session = new SessionMock();
    if (user) {
      session.user.set(user);
      session.status.set('authenticated');
    }

    TestBed.configureTestingModule({
      imports: [PublicShell],
      providers: provideTestProviders([
        provideRouter(routes),
        { provide: SessionService, useValue: session },
        { provide: AuthService, useValue: authMock() },
        { provide: NotificationPollingService, useValue: pollingMock() },
        { provide: ToastService, useValue: { success: vi.fn(), info: vi.fn(), warn: vi.fn(), error: vi.fn() } },
      ]),
    });

    const fixture = TestBed.createComponent(PublicShell);
    fixture.detectChanges();
    return fixture;
  }

  it('renders the brand and guest navigation', () => {
    const fixture = create(null);
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';

    expect(text).toContain('Горный прокат');
    expect(text).toContain('Поиск');
    expect(text).toContain('Войти');
    expect(text).toContain('Зарегистрироваться');
  });

  it('shows client-only links for a CLIENT and hides guest actions', () => {
    const fixture = create(clientUserFixture());
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';

    expect(text).toContain('Мои брони');
    expect(text).toContain('Мои аренды');
    expect(text).toContain('Иван Клиентов');
    expect(text).not.toContain('Зарегистрироваться');
  });

  it('shows "В служебную часть" for staff', () => {
    const fixture = create(employeeUserFixture());
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';

    expect(text).toContain('В служебную часть');
    expect(text).not.toContain('Мои брони');
  });

  it('marks the active navigation item', async () => {
    const fixture = create(clientUserFixture());
    const router = TestBed.inject(Router);

    await router.navigateByUrl('/search');
    await fixture.whenStable();
    fixture.detectChanges();

    const searchLink = findAnchor(fixture.nativeElement as HTMLElement, 'Поиск');
    expect(isActive(searchLink)).toBe(true);
  });

  it('opens the mobile drawer from the hamburger button', async () => {
    vi.spyOn(window, 'matchMedia').mockImplementation(
      (query: string) =>
        ({
          matches: true,
          media: query,
          onchange: null,
          addListener: vi.fn(),
          removeListener: vi.fn(),
          addEventListener: vi.fn(),
          removeEventListener: vi.fn(),
          dispatchEvent: vi.fn(() => false),
        }) as unknown as MediaQueryList,
    );

    const fixture = create(null);
    const menuButton = (Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll('button'),
    ) as HTMLButtonElement[]).find((button) => {
      const label = button.getAttribute('aria-label') ?? '';
      return /меню/i.test(label) || button.querySelector('.pi-bars') !== null;
    });

    expect(menuButton).toBeDefined();
    menuButton?.click();
    fixture.detectChanges();
    await fixture.whenStable();

    expect(document.body.querySelector('.p-drawer')).not.toBeNull();
  });
});
