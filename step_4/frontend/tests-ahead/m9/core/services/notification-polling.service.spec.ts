import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';

import { NotificationApi } from '@api/notification.api';
import { RuntimeConfigService } from '@core/config/runtime-config.service';
import type { RuntimeConfig } from '@core/config/runtime-config.model';
import type { UnreadCount } from '@models/notification.model';
import { NotificationPollingService } from './notification-polling.service';
import { problemFixture } from '../../../../_shared8/ahead89-fixtures';

describe('NotificationPollingService (shell lifecycle)', () => {
  let service: NotificationPollingService;
  let api: { unreadCount: ReturnType<typeof vi.fn> };
  let hidden = false;

  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2026-12-10T10:00:00'));
    hidden = false;
    Object.defineProperty(document, 'hidden', { configurable: true, get: () => hidden });
    api = { unreadCount: vi.fn() };
    const config = signal<RuntimeConfig>({ apiBaseUrl: 'http://api.test', notificationPollMs: 45000 });
    TestBed.configureTestingModule({
      providers: [
        NotificationPollingService,
        { provide: NotificationApi, useValue: api },
        { provide: RuntimeConfigService, useValue: { config: config.asReadonly(), apiBaseUrl: signal('http://api.test') } },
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

  it('polls every 45 seconds and stops', async () => {
    api.unreadCount.mockReturnValue(of({ count: 3 }));
    service.start();
    await vi.advanceTimersByTimeAsync(45000);
    expect(api.unreadCount).toHaveBeenCalled();
    service.stop();
    const calls = api.unreadCount.mock.calls.length;
    await vi.advanceTimersByTimeAsync(90000);
    expect(api.unreadCount).toHaveBeenCalledTimes(calls);
  });

  it('pauses while hidden and refreshes immediately when visible', async () => {
    api.unreadCount.mockReturnValue(of({ count: 1 }));
    service.start();
    await vi.advanceTimersByTimeAsync(45000);
    const before = api.unreadCount.mock.calls.length;
    setHidden(true);
    await vi.advanceTimersByTimeAsync(90000);
    expect(api.unreadCount).toHaveBeenCalledTimes(before);
    setHidden(false);
    await vi.advanceTimersByTimeAsync(0);
    expect(api.unreadCount).toHaveBeenCalledTimes(before + 1);
  });

  it('does not overlap requests', async () => {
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

  it('keeps the last count and stays silent on errors', async () => {
    api.unreadCount.mockReturnValue(throwError(() => problemFixture({ status: 500 })));
    service.setCount(5);
    service.start();
    await vi.advanceTimersByTimeAsync(45000);
    expect(service.unreadCount()).toBe(5);
  });
});
