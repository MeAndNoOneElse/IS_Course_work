import { Component, computed, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';

import { AuthService } from '@core/auth/auth.service';
import { ConfirmService } from '@core/services/confirm.service';
import { SessionService, type SessionStatus } from '@core/auth/session.service';
import { NotificationPollingService } from '@core/services/notification-polling.service';
import { PageTitleService } from '@core/services/page-title.service';
import { ToastService } from '@core/services/toast.service';
import type { User } from '@models/auth.model';
import type { Role } from '@models/enums';
import { StaffShell } from './staff-shell';
import { provideTestProviders } from '../../../testing/test-providers';
import { employeeUserFixture, managerUserFixture } from '../../../testing/fixtures';

@Component({ standalone: true, template: '' })
class DummyPage {}

const routes = [
  { path: 'app', component: DummyPage, children: [
    { path: '', component: DummyPage },
    { path: 'bookings', component: DummyPage },
    { path: 'rents', component: DummyPage },
    { path: 'inventory', component: DummyPage },
    { path: 'repairs', component: DummyPage },
    { path: 'transfers', component: DummyPage },
    { path: 'notifications', component: DummyPage },
    { path: 'analytics', component: DummyPage },
    { path: 'admin/employees', component: DummyPage },
  ] },
  { path: '**', component: DummyPage },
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
    homeFor: vi.fn(() => '/app'),
    logout: vi.fn(),
    clearSession: vi.fn(),
    restoreSession: vi.fn(),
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

// Covers FR-UI-SHELL-02, PLAYBOOK §5.5 (StaffShell), Module M1.
describe('StaffShell', () => {
  function create(
    user: User,
    unreadCount = 0,
  ): {
    fixture: ComponentFixture<StaffShell>;
    polling: ReturnType<typeof pollingMock>;
  } {
    const session = new SessionMock();
    session.user.set(user);
    session.status.set('authenticated');
    const polling = pollingMock(unreadCount);

    TestBed.configureTestingModule({
      imports: [StaffShell],
      providers: provideTestProviders([
        provideRouter(routes),
        { provide: SessionService, useValue: session },
        { provide: AuthService, useValue: authMock() },
        { provide: PageTitleService, useValue: { set: vi.fn(), reset: vi.fn() } },
        { provide: ToastService, useValue: { success: vi.fn(), info: vi.fn(), warn: vi.fn(), error: vi.fn() } },
        { provide: NotificationPollingService, useValue: polling },
      ]),
    });

    const fixture = TestBed.createComponent(StaffShell);
    fixture.detectChanges();
    return { fixture, polling };
  }

  function pollingMock(unreadCount: number) {
    return {
      unreadCount: signal(unreadCount),
      start: vi.fn(),
      stop: vi.fn(),
      refreshNow: vi.fn(),
      setCount: vi.fn(),
      decrement: vi.fn(),
    };
  }

  it('shows the core staff menu to an EMPLOYEE without manager-only sections', () => {
    const { fixture } = create(employeeUserFixture());
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';

    for (const label of [
      'Обзор',
      'Брони',
      'Аренды',
      'Инвентарь',
      'Ремонт',
      'Перевозки',
      'Уведомления',
    ]) {
      expect(text).toContain(label);
    }

    expect(text).not.toContain('Аналитика');
    expect(text).not.toContain('Справочники');
  });

  it('shows manager-only sections to a MANAGER', () => {
    const { fixture } = create(managerUserFixture());
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';

    expect(text).toContain('Аналитика');
    expect(text).toContain('Справочники');
  });

  it('shows the employee spot address in the topbar', () => {
    const { fixture } = create(employeeUserFixture());
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';

    expect(text).toContain('ул. Горная, 1');
  });

  it('renders the notification bell with aria-label and hides the badge at zero', () => {
    const { fixture } = create(employeeUserFixture(), 0);
    const bell = (fixture.nativeElement as HTMLElement).querySelector('[aria-label="Уведомления"]');

    expect(bell).not.toBeNull();
    expect((bell?.textContent ?? '').trim()).not.toBe('0');
    expect((fixture.nativeElement as HTMLElement).querySelector('.p-badge')).toBeNull();
  });

  it('marks the active sidebar item', async () => {
    const { fixture } = create(employeeUserFixture());
    const router = TestBed.inject(Router);

    await router.navigateByUrl('/app/bookings');
    await fixture.whenStable();
    fixture.detectChanges();

    const bookingsLink = findAnchor(fixture.nativeElement as HTMLElement, 'Брони');
    expect(isActive(bookingsLink)).toBe(true);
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

    const { fixture } = create(employeeUserFixture());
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

  // Guard: колокольчик ведёт в раздел уведомлений (fixes #3).
  it('navigates to /app/notifications from the bell click', async () => {
    const { fixture } = create(employeeUserFixture(), 2);
    const router = TestBed.inject(Router);
    const navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);

    const bell = (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('.gp-bell');
    expect(bell).not.toBeNull();
    bell?.click();
    fixture.detectChanges();
    await fixture.whenStable();

    expect(JSON.stringify(navigateByUrl.mock.calls)).toContain('/app/notifications');
  });

  // Guard: выход требует подтверждения (fixes #8) — отказ не выходит.
  it('does not log out when logout confirmation is rejected', async () => {
    const { fixture } = create(employeeUserFixture());
    const auth = TestBed.inject(AuthService) as unknown as ReturnType<typeof authMock>;
    // Штуб нейтрализует известный бейзлайн-баг (logout вызывается без подтверждения).
    auth.logout.mockReturnValue(of(void 0));
    const confirm = TestBed.inject(ConfirmService);
    const confirmSpy = vi.spyOn(confirm, 'confirm').mockResolvedValue(false);

    findButtonByText(fixture.nativeElement as HTMLElement, 'Выйти')?.click();
    fixture.detectChanges();
    await fixture.whenStable();

    expect(confirmSpy).toHaveBeenCalled();
    expect(auth.logout).not.toHaveBeenCalled();
  });

  // Guard: подтверждённый выход выполняет logout (fixes #8).
  it('logs out when logout confirmation is accepted', async () => {
    const { fixture } = create(employeeUserFixture());
    const auth = TestBed.inject(AuthService) as unknown as ReturnType<typeof authMock>;
    auth.logout.mockReturnValue(of(void 0));
    const confirm = TestBed.inject(ConfirmService);
    const confirmSpy = vi.spyOn(confirm, 'confirm').mockResolvedValue(true);

    findButtonByText(fixture.nativeElement as HTMLElement, 'Выйти')?.click();
    fixture.detectChanges();
    await fixture.whenStable();

    expect(confirmSpy).toHaveBeenCalled();
    expect(auth.logout).toHaveBeenCalled();
  });
});

function findButtonByText(root: ParentNode, text: string): HTMLButtonElement | null {
  return (
    (Array.from(root.querySelectorAll<HTMLButtonElement>('button')).find((button) =>
      (button.textContent ?? '').includes(text),
    ) ?? null)
  );
}
