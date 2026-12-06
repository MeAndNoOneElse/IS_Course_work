import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';

import { NotificationApi } from '@api/notification.api';
import { RuntimeConfigService } from '@core/config/runtime-config.service';
import type { RuntimeConfig } from '@core/config/runtime-config.model';
import type { UnreadCount } from '@models/notification.model';
import { ToastService } from './toast.service';
import { NotificationPollingService } from './notification-polling.service';
import { problemFixture } from '../../../testing/fixtures';

function notificationApiMock() {
  return {
    list: vi.fn(),
    unreadCount: vi.fn(),
    markRead: vi.fn(),
    markAllRead: vi.fn(),
    create: vi.fn(),
  };
}

// Covers FR-UI-SHELL-03, PLAYBOOK §4.8, Module M1.
describe('NotificationPollingService', () => {
  let service: NotificationPollingService;
  let api: ReturnType<typeof notificationApiMock>;
  let toast: { error: ReturnType<typeof vi.fn>; success: ReturnType<typeof vi.fn> };
  let hidden = false;

  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2026-12-10T10:00:00'));
    hidden = false;
    Object.defineProperty(document, 'hidden', {
      configurable: true,
      get: () => hidden,
    });

    api = notificationApiMock();
    toast = { error: vi.fn(), success: vi.fn() };
    const config = signal<RuntimeConfig>({
      apiBaseUrl: 'http://api.test',
      notificationPollMs: 45000,
    });

    TestBed.configureTestingModule({
      providers: [
        NotificationPollingService,
        { provide: NotificationApi, useValue: api },
        {
          provide: RuntimeConfigService,
          useValue: { config: config.asReadonly(), apiBaseUrl: signal('http://api.test') },
        },
        { provide: ToastService, useValue: toast },
      ],
    });
    service = TestBed.inject(NotificationPollingService);
  });

  afterEach(() => {
    service.stop();
    Object.defineProperty(document, 'hidden', { configurable: true, value: false });
    vi.useRealTimers();
  });

  function setHidden(value: boolean): void {
    hidden = value;
    document.dispatchEvent(new Event('visibilitychange'));
  }

  it('polls every 45 seconds and stops on stop()', async () => {
    api.unreadCount.mockReturnValue(of({ count: 3 }));

    service.start();
    await vi.advanceTimersByTimeAsync(45000);

    const callsAfterStart = api.unreadCount.mock.calls.length;
    expect(callsAfterStart).toBeGreaterThanOrEqual(1);
    expect(service.unreadCount()).toBe(3);

    service.stop();
    await vi.advanceTimersByTimeAsync(90000);

    expect(api.unreadCount).toHaveBeenCalledTimes(callsAfterStart);
  });

  it('start() is idempotent', async () => {
    api.unreadCount.mockReturnValue(of({ count: 1 }));

    service.start();
    service.start();
    await vi.advanceTimersByTimeAsync(45000);

    const firstWindow = api.unreadCount.mock.calls.length;
    expect(firstWindow).toBeGreaterThanOrEqual(1);
    expect(firstWindow).toBeLessThanOrEqual(2);

    await vi.advanceTimersByTimeAsync(45000);
    expect(api.unreadCount.mock.calls.length).toBe(firstWindow + 1);
  });

  it('pauses while the tab is hidden and refreshes immediately when visible again', async () => {
    api.unreadCount.mockReturnValue(of({ count: 2 }));

    service.start();
    await vi.advanceTimersByTimeAsync(45000);
    const beforeHidden = api.unreadCount.mock.calls.length;

    setHidden(true);
    await vi.advanceTimersByTimeAsync(90000);
    expect(api.unreadCount).toHaveBeenCalledTimes(beforeHidden);

    setHidden(false);
    await vi.advanceTimersByTimeAsync(0);
    expect(api.unreadCount).toHaveBeenCalledTimes(beforeHidden + 1);
  });

  it('does not start a second request while one is in flight', async () => {
    const pending = new Subject<UnreadCount>();
    api.unreadCount.mockReturnValue(pending.asObservable());

    service.start();
    await vi.advanceTimersByTimeAsync(45000);
    expect(api.unreadCount).toHaveBeenCalledTimes(1);

    await vi.advanceTimersByTimeAsync(90000);
    expect(api.unreadCount).toHaveBeenCalledTimes(1);

    pending.next({ count: 1 });
    pending.complete();

    await vi.advanceTimersByTimeAsync(45000);
    expect(api.unreadCount).toHaveBeenCalledTimes(2);
  });

  it('degrades silently and keeps the last count on polling errors', async () => {
    api.unreadCount.mockReturnValue(
      throwError(() => problemFixture({ status: 500, code: 'INTERNAL_ERROR' })),
    );

    service.setCount(5);
    service.start();
    await vi.advanceTimersByTimeAsync(45000);

    expect(service.unreadCount()).toBe(5);
    expect(toast.error).not.toHaveBeenCalled();
  });

  it('supports local count updates for read/read-all without polling', () => {
    service.setCount(3);
    expect(service.unreadCount()).toBe(3);

    service.decrement();
    expect(service.unreadCount()).toBe(2);

    service.setCount(0);
    service.decrement();
    expect(service.unreadCount()).toBe(0);
  });

  it('refreshNow() triggers an immediate request while started', async () => {
    api.unreadCount.mockReturnValue(of({ count: 4 }));

    service.start();
    await vi.advanceTimersByTimeAsync(45000);
    const before = api.unreadCount.mock.calls.length;

    service.refreshNow();
    await vi.advanceTimersByTimeAsync(0);

    expect(api.unreadCount.mock.calls.length).toBeGreaterThan(before);
  });
});
