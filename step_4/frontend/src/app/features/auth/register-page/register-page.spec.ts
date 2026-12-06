import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';
import { MessageService } from 'primeng/api';

import { NotificationPollingService } from '@core/services/notification-polling.service';
import { REFRESH_TOKEN_KEY } from '@core/auth/token-storage.service';
import { RegisterPage } from './register-page';
import {
  AHEAD_API,
  AheadDummyPage,
  byControl,
  createPage,
  findButtonByText,
  innerInput,
  rootText,
  setField,
  setInput,
} from '../../../../testing/ahead-page-harness';
import {
  clientUserFixture,
  problemFixture,
  tokenResponseFixture,
} from '../../../../testing/fixtures';

const routes = [
  { path: 'register', component: AheadDummyPage },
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

// Covers FR-UI-AUTH-02, PLAYBOOK §8 M2, Module M2.
describe('RegisterPage', () => {
  let fixture: ComponentFixture<RegisterPage>;
  let http: HttpTestingController;
  let router: Router;
  let navigate: ReturnType<typeof vi.spyOn>;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;
  let add: ReturnType<typeof vi.spyOn>;

  function create(): void {
    fixture = createPage(RegisterPage, [
      provideRouter(routes),
      { provide: NotificationPollingService, useValue: pollingMock() },
    ]);
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    const messages = TestBed.inject(MessageService);
    add = vi.spyOn(messages, 'add');
  }

  function fill(values: {
    name?: string;
    email?: string;
    password?: string;
    passwordConfirm?: string;
  }): void {
    const root = fixture.nativeElement as HTMLElement;
    setField(root, 'name', values.name ?? 'Новый Клиент');
    setField(root, 'email', values.email ?? 'new@demo.ru');
    setField(root, 'password', values.password ?? 'Password1!');
    setField(root, 'passwordConfirm', values.passwordConfirm ?? values.password ?? 'Password1!');
    fixture.detectChanges();
  }

  function submit(): void {
    const button = findButtonByText(fixture.nativeElement as HTMLElement, 'Зарегистрироваться');
    expect(button).not.toBeNull();
    button?.click();
    fixture.detectChanges();
  }

  function fieldValue(name: string): string {
    return innerInput(byControl(fixture.nativeElement as HTMLElement, name))?.value ?? '';
  }

  afterEach(() => {
    http.verify();
  });

  it('blocks registration with empty required fields', () => {
    create();
    submit();

    expect(http.match(() => true)).toHaveLength(0);
    expect(
      (fixture.nativeElement as HTMLElement).querySelectorAll('[aria-invalid="true"]').length,
    ).toBeGreaterThan(0);
  });

  it('blocks a password shorter than 8 characters', () => {
    create();
    fill({ password: 'short', passwordConfirm: 'short' });
    submit();

    expect(http.match(() => true)).toHaveLength(0);
    expect(byControl(fixture.nativeElement as HTMLElement, 'password')?.getAttribute('aria-invalid')).toBe(
      'true',
    );
  });

  it('blocks a password longer than 72 bytes', () => {
    create();
    fill({ password: 'A'.repeat(73) + 'a1', passwordConfirm: 'A'.repeat(73) + 'a1' });
    submit();

    expect(http.match(() => true)).toHaveLength(0);
  });

  it('blocks mismatched password confirmation in the UI', () => {
    create();
    fill({ password: 'Password1!', passwordConfirm: 'Password2!' });
    submit();

    expect(http.match(() => true)).toHaveLength(0);
    expect(rootText(fixture)).toMatch(/не совпад/i);
    expect(fieldValue('passwordConfirm')).toBe('Password2!');
  });

  it('registers a client, stores tokens, toasts, and redirects to /search', async () => {
    create();
    fill({ name: 'Новый Клиент', email: 'new@demo.ru' });
    submit();

    const req = http.expectOne(`${AHEAD_API}/auth/client/register`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      name: 'Новый Клиент',
      email: 'new@demo.ru',
      password: 'Password1!',
    });
    req.flush(
      tokenResponseFixture({
        user: clientUserFixture({ name: 'Новый Клиент', email: 'new@demo.ru' }),
      }),
    );

    await fixture.whenStable();
    fixture.detectChanges();

    expect(
      JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls]),
    ).toContain('/search');
    expect(JSON.stringify(add.mock.calls)).toContain('Регистрация завершена');
    expect(localStorage.getItem(REFRESH_TOKEN_KEY)).not.toBeNull();
  });

  it('shows an inline EMAIL_TAKEN error for 409', async () => {
    create();
    fill({ email: 'taken@demo.ru' });
    submit();

    http.expectOne(`${AHEAD_API}/auth/client/register`).flush(
      problemFixture({
        status: 409,
        code: 'EMAIL_TAKEN',
        detail: 'Email уже используется',
      }),
      { status: 409, statusText: 'Conflict', headers: { 'Content-Type': 'application/problem+json' } },
    );
    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toContain('Этот email уже используется');
    expect(fieldValue('email')).toBe('taken@demo.ru');
  });

  it('does not log passwords', () => {
    const log = vi.spyOn(console, 'log').mockImplementation(() => undefined);
    const info = vi.spyOn(console, 'info').mockImplementation(() => undefined);
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => undefined);
    const error = vi.spyOn(console, 'error').mockImplementation(() => undefined);

    create();
    fill({ password: 'SecretPassword1!', passwordConfirm: 'SecretPassword1!' });
    submit();

    const printed = [...log.mock.calls, ...info.mock.calls, ...warn.mock.calls, ...error.mock.calls]
      .flat()
      .map((value) => String(value))
      .join(' ');
    expect(printed).not.toContain('SecretPassword1!');

    http.expectOne(`${AHEAD_API}/auth/client/register`).flush(tokenResponseFixture());
  });
});
