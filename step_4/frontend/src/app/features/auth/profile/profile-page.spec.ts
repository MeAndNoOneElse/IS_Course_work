import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';
import { MessageService } from 'primeng/api';

import { SessionService } from '@core/auth/session.service';
import { ConfirmService } from '@core/services/confirm.service';
import { TokenStorage, REFRESH_TOKEN_KEY } from '@core/auth/token-storage.service';
import { NotificationPollingService } from '@core/services/notification-polling.service';
import { ProfilePage } from './profile-page';
import {
  AHEAD_API,
  AheadDummyPage,
  createPage,
  findButtonByText,
  provideAheadProviders,
  rootText,
} from '../../../../testing/ahead-page-harness';
import {
  employeeTokenFixture,
  employeeUserFixture,
  problem401Fixture,
  problemNetworkFixture,
} from '../../../../testing/fixtures';

const routes = [
  { path: 'profile', component: AheadDummyPage },
  { path: 'login', component: AheadDummyPage },
  { path: '', component: AheadDummyPage, pathMatch: 'full' as const },
  { path: '**', component: AheadDummyPage },
];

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

// Covers FR-UI-AUTH-04/05 (U006/U008 unsupported), PLAYBOOK §8 M2, Module M2.
describe('ProfilePage', () => {
  let fixture: ComponentFixture<ProfilePage>;
  let http: HttpTestingController;
  let router: Router;
  let navigate: ReturnType<typeof vi.spyOn>;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;
  let add: ReturnType<typeof vi.spyOn>;
  let session: SessionService;

  function create(): void {
    TestBed.configureTestingModule({
      imports: [ProfilePage],
      providers: provideAheadProviders([
        provideRouter(routes),
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { queryParamMap: convertToParamMap({}) }, queryParamMap: of(convertToParamMap({})) },
        },
        { provide: NotificationPollingService, useValue: pollingMock() },
      ]),
    });
    session = TestBed.inject(SessionService);
    session.applyTokenResponse(employeeTokenFixture());
    fixture = TestBed.createComponent(ProfilePage);
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    const messages = TestBed.inject(MessageService);
    add = vi.spyOn(messages, 'add');
  }

  function flushMe(): void {
    http.expectOne(`${AHEAD_API}/auth/me`).flush(employeeUserFixture());
  }

  afterEach(() => {
    http.verify();
  });

  it('reads /auth/me and shows read-only profile fields in Russian', async () => {
    create();
    flushMe();
    await fixture.whenStable();
    fixture.detectChanges();

    const text = rootText(fixture);
    expect(text).toContain('Пётр Кассиров');
    expect(text).toContain('cashier@demo.ru');
    expect(text).toContain('Сотрудник');
    expect(text).toContain('Кассир');
    expect(text).toContain('ул. Горная, 1');
    expect(
      (fixture.nativeElement as HTMLElement).querySelector('a[href^="mailto:"]'),
    ).not.toBeNull();
  });

  it('does not expose edit/profile/password actions (U006/U008 unsupported)', async () => {
    create();
    flushMe();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Изменить')).toBeNull();
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Сменить пароль')).toBeNull();
    expect(rootText(fixture)).not.toContain('Изменить профиль');
  });

  it('logs out from the profile page after confirmation, clears tokens, toasts, and goes to /', async () => {
    create();
    flushMe();
    await fixture.whenStable();
    fixture.detectChanges();

    // fixes #8: подтверждение выхода обязательно; отказ не выходит.
    const confirm = TestBed.inject(ConfirmService);
    const confirmSpy = vi.spyOn(confirm, 'confirm').mockResolvedValue(false);

    findButtonByText(fixture.nativeElement as HTMLElement, 'Выйти')?.click();
    fixture.detectChanges();
    await fixture.whenStable();

    expect(http.match((request) => request.url === `${AHEAD_API}/auth/logout`)).toHaveLength(0);

    confirmSpy.mockResolvedValue(true);
    findButtonByText(fixture.nativeElement as HTMLElement, 'Выйти')?.click();
    fixture.detectChanges();
    await fixture.whenStable();

    const req = http.expectOne(`${AHEAD_API}/auth/logout`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ refreshToken: 'refresh-token-1' });
    req.flush(null, { status: 204, statusText: 'No Content' });

    await fixture.whenStable();
    fixture.detectChanges();

    expect(
      JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls]),
    ).toContain('/');
    expect(JSON.stringify(add.mock.calls)).toContain('Вы вышли');
    expect(localStorage.getItem(REFRESH_TOKEN_KEY)).toBeNull();
  });

  it('redirects to /login when /auth/me returns 401', async () => {
    create();

    http.expectOne(`${AHEAD_API}/auth/me`).flush(
      problem401Fixture(),
      { status: 401, statusText: 'Unauthorized', headers: { 'Content-Type': 'application/problem+json' } },
    );
    await fixture.whenStable();
    fixture.detectChanges();

    expect(
      JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls]),
    ).toContain('/login');
  });

  it('shows the network panel with retry when /auth/me cannot be reached', async () => {
    create();

    http.expectOne(`${AHEAD_API}/auth/me`).error(new ProgressEvent('error'));
    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toContain('Нет связи с сервером');
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Повторить')).not.toBeNull();
  });
});
