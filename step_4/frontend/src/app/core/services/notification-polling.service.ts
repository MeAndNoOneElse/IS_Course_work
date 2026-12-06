import { Injectable, inject, signal } from '@angular/core';

import { NotificationApi } from '@api/notification.api';
import { RuntimeConfigService } from '@core/config/runtime-config.service';

const DEFAULT_POLL_MS = 45_000;

@Injectable({ providedIn: 'root' })
export class NotificationPollingService {
  private readonly api = inject(NotificationApi);
  private readonly runtimeConfig = inject(RuntimeConfigService);

  private readonly count = signal(0);
  readonly unreadCount = this.count.asReadonly();

  private timer: ReturnType<typeof setInterval> | null = null;
  private started = false;
  private inFlight = false;

  start(): void {
    if (this.started) {
      return;
    }
    this.started = true;
    document.addEventListener('visibilitychange', this.onVisibilityChange);
    this.refreshNow();
    this.schedule();
  }

  stop(): void {
    this.started = false;
    this.clearTimer();
    document.removeEventListener('visibilitychange', this.onVisibilityChange);
  }

  refreshNow(): void {
    if (!this.started || this.inFlight) {
      return;
    }
    this.inFlight = true;
    this.api.unreadCount().subscribe({
      next: (value) => {
        this.count.set(Math.max(0, value.count));
        this.inFlight = false;
      },
      error: () => {
        this.inFlight = false;
      },
    });
  }

  setCount(value: number): void {
    this.count.set(Math.max(0, Math.trunc(value)));
  }

  decrement(): void {
    this.count.update((value) => Math.max(0, value - 1));
  }

  private schedule(): void {
    this.clearTimer();
    const interval = this.runtimeConfig.config().notificationPollMs ?? DEFAULT_POLL_MS;
    this.timer = setInterval(() => {
      if (!document.hidden) {
        this.refreshNow();
      }
    }, interval);
  }

  private clearTimer(): void {
    if (this.timer !== null) {
      clearInterval(this.timer);
      this.timer = null;
    }
  }

  private readonly onVisibilityChange = (): void => {
    if (!this.started) {
      return;
    }
    if (document.hidden) {
      this.clearTimer();
      return;
    }
    this.refreshNow();
    this.schedule();
  };
}
