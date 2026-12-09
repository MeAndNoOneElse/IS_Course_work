import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';
import { MessageService } from 'primeng/api';

import { NotificationPollingService } from '@core/services/notification-polling.service';
import { REFRESH_TOKEN_KEY } from '@core/auth/token-storage.service';
import { LoginPage } from './login-page';
import {
  AHEAD_API,
  AheadDummyPage,
  createPage,
  findButtonByText,
  rootText,
  setInput,
} from '../../../../testing/ahead-page-harness';
import {
  clientUserFixture,
  employeeUserFixture,
  problem400Fixture,
  problem401Fixture,
  tokenResponseFixture,
} from '../../../../testing/fixtures';

const routes = [
  { path: 'login', component: AheadDummyPage },
  { path: 'app', component: AheadDummyPage },
  { path: 'profile', component: AheadDummyPage },
  { path: 'search', component: AheadDummyPage },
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

// Covers FR-UI-AUTH-01, PLAYBOOK §8 M2, Module M2.
describe('LoginPage', () => {
  let fixture: ComponentFixture<LoginPage>;
  let http: HttpTestingController;
  let router: Router;
  let navigate: ReturnType<typeof vi.spyOn>;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;
  let messages: MessageService;
  let add: ReturnType<typeof vi.spyOn>;
  const routeStub = {
    snapshot: { queryParamMap: convertToParamMap({}) },
    queryParamMap: of(convertToParamMap({})),
  };

  function setReturnUrl(url: string | null): void {
    routeStub.snapshot.queryParamMap = convertToParamMap(url ? { returnUrl: url } : {});
    routeStub.queryParamMap = of(convertToParamMap(url ? { returnUrl: url } : {}));
  }

  function create(returnUrl: string | null = null): void {
    setReturnUrl(returnUrl);
    fixture = createPage(LoginPage, [
      provideRouter(routes),
      { provide: ActivatedRoute, useValue: routeStub },
      { provide: NotificationPollingService, useValue: pollingMock() },
    ]);
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    messages = TestBed.inject(MessageService);
    add = vi.spyOn(messages, 'add');
  }

  function emailInput(): HTMLInputElement {
    return (fixture.nativeElement as HTMLElement).querySelector<HTMLInputElement>(
      'input[type="email"]',
    ) as HTMLInputElement;
  }

  function passwordInput(): HTMLInputElement {
    return (fixture.nativeElement as HTMLElement).querySelector<HTMLInputElement>(
      'input[type="password"]',
    ) as HTMLInputElement;
  }

  function fill(email: string, password: string): void {
    setInput(emailInput(), email);
    setInput(passwordInput(), password);
    fixture.detectChanges();
  }

  function submit(): void {
    const button = findButtonByText(fixture.nativeElement as HTMLElement, 'Войти');
    expect(button).not.toBeNull();
    button?.click();
    fixture.detectChanges();
  }

  afterEach(() => {
    http.verify();
  });

  it('renders email/password fields, primary login, and the register link', () => {
    create();
    const text = rootText(fixture);

    expect(emailInput()).not.toBeNull();
    expect(passwordInput()).not.toBeNull();
    expect(text).toContain('Войти');
    expect(text).toContain('Зарегистрироваться');
  });

  it('blocks submit when required fields are empty', () => {
    create();
    submit();

    expect(http.match(() => true)).toHaveLength(0);
    expect(
      (fixture.nativeElement as HTMLElement).querySelectorAll('[aria-invalid="true"]').length,
    ).toBeGreaterThan(0);
  });

  it('blocks an invalid email before sending a request', () => {
    create();
    fill('not-an-email', 'Password1!');
    submit();

    expect(http.match(() => true)).toHaveLength(0);
    expect(emailInput().getAttribute('aria-invalid')).toBe('true');
  });

  it('blocks a password shorter than 8 characters', () => {
    create();
    fill('client@demo.ru', 'short');
    submit();

    expect(http.match(() => true)).toHaveLength(0);
    expect(passwordInput().getAttribute('aria-invalid')).toBe('true');
  });

  it('logs in, applies tokens, toasts, and redirects to a safe returnUrl', async () => {
    create('/profile');
    fill('cashier@demo.ru', 'Password1!');
    submit();

    const req = http.expectOne(`${AHEAD_API}/auth/login`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ email: 'cashier@demo.ru', password: 'Password1!' });
    req.flush(tokenResponseFixture({ user: employeeUserFixture() }));

    await fixture.whenStable();
    fixture.detectChanges();

    expect(
      JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls]),
    ).toContain('/profile');
    expect(JSON.stringify(add.mock.calls)).toContain('Вы вошли');
    expect(localStorage.getItem(REFRESH_TOKEN_KEY)).toBe('refresh-token-1');
  });

  it('sends CLIENT without returnUrl to /search', async () => {
    create();
    fill('client@demo.ru', 'Password1!');
    submit();

    http.expectOne(`${AHEAD_API}/auth/login`).flush(
      tokenResponseFixture({ user: clientUserFixture() }),
    );
    await fixture.whenStable();
    fixture.detectChanges();

    expect(
      JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls]),
    ).toContain('/search');
  });

  it('shows an inline error for 401 INVALID_CREDENTIALS, clears password, keeps email', async () => {
    create();
    fill('client@demo.ru', 'WrongPassword1!');
    submit();

    http.expectOne(`${AHEAD_API}/auth/login`).flush(
      problem401Fixture('INVALID_CREDENTIALS'),
      { status: 401, statusText: 'Unauthorized', headers: { 'Content-Type': 'application/problem+json' } },
    );
    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toContain('Неверный email или пароль');
    expect(emailInput().value).toBe('client@demo.ru');
    expect(passwordInput().value).toBe('');
    expect(navigate).not.toHaveBeenCalled();
  });

  it('renders server field errors for 400 VALIDATION_ERROR', async () => {
    create();
    fill('client@demo.ru', 'Password1!');
    submit();

    http.expectOne(`${AHEAD_API}/auth/login`).flush(
      problem400Fixture([{ field: 'email', message: 'Некорректный email' }]),
      { status: 400, statusText: 'Bad Request', headers: { 'Content-Type': 'application/problem+json' } },
    );
    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toContain('Некорректный email');
  });

  it('shows the network panel with retry on transport failure', async () => {
    create();
    fill('client@demo.ru', 'Password1!');
    submit();

    http.expectOne(`${AHEAD_API}/auth/login`).error(new ProgressEvent('error'));
    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toContain('Нет связи с сервером');
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Повторить')).not.toBeNull();
  });

  it('disables the submit button and shows a spinner while the request is in flight', () => {
    create();
    fill('client@demo.ru', 'Password1!');
    submit();

    const button = findButtonByText(fixture.nativeElement as HTMLElement, 'Войти');
    expect(button?.disabled).toBe(true);
    expect(
      (fixture.nativeElement as HTMLElement).querySelector(
        '.pi-spinner, .p-button-loading-icon, .p-progress-spinner, [role="progressbar"]',
      ),
    ).not.toBeNull();

    http.expectOne(`${AHEAD_API}/auth/login`).flush(tokenResponseFixture());
  });
});
