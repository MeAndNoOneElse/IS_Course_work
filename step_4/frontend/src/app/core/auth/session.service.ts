import { computed, inject, Injectable, signal } from '@angular/core';
import { finalize, switchMap } from 'rxjs';

import { AuthApi } from '@api/auth.api';
import { NotificationPollingService } from '@core/services/notification-polling.service';
import type { TokenResponse, User } from '@models/auth.model';
import type { Role } from '@models/enums';

import { TokenStorage } from './token-storage.service';

export type SessionStatus = 'unknown' | 'restoring' | 'guest' | 'authenticated';

@Injectable({ providedIn: 'root' })
export class SessionService {
  private readonly authApi = inject(AuthApi);
  private readonly tokens = inject(TokenStorage);
  private readonly polling = inject(NotificationPollingService);

  private readonly currentUser = signal<User | null>(null);
  private readonly currentStatus = signal<SessionStatus>('unknown');
  private restorePromise: Promise<void> | null = null;

  readonly user = this.currentUser.asReadonly();
  readonly status = this.currentStatus.asReadonly();
  readonly initialized = computed(() => {
    const status = this.currentStatus();
    return status === 'guest' || status === 'authenticated';
  });
  readonly isAuthenticated = computed(() => this.currentStatus() === 'authenticated');
  readonly role = computed<Role | null>(() => this.currentUser()?.role ?? null);
  readonly isStaff = computed(() => {
    const role = this.role();
    return role === 'EMPLOYEE' || role === 'MANAGER';
  });
  readonly isManager = computed(() => this.role() === 'MANAGER');

  applyTokenResponse(response: TokenResponse): void {
    this.tokens.writeAccessToken(response.accessToken);
    this.tokens.writeRefreshToken(response.refreshToken);
    this.currentUser.set(response.user);
    this.currentStatus.set('authenticated');
  }

  setUser(user: User): void {
    this.currentUser.set(user);
  }

  clear(): void {
    this.tokens.clear();
    this.currentUser.set(null);
    this.currentStatus.set('guest');
    this.polling.stop();
  }

  restore(): Promise<void> {
    if (this.restorePromise) {
      return this.restorePromise;
    }

    const refreshToken = this.tokens.readRefreshToken();
    if (!refreshToken) {
      this.currentUser.set(null);
      this.currentStatus.set('guest');
      return Promise.resolve();
    }

    this.currentStatus.set('restoring');

    const base = new Promise<void>((resolve) => {
      this.authApi
        .refresh({ refreshToken })
        .pipe(
          switchMap((response) => {
            this.applyTokenResponse(response);
            return this.authApi.me();
          }),
          finalize(() => resolve()),
        )
        .subscribe({
          next: (user) => {
            this.currentUser.set(user);
            this.currentStatus.set('authenticated');
          },
          error: () => {
            this.clear();
          },
        });
    });

    const tracked = base.finally(() => {
      if (this.restorePromise === tracked) {
        this.restorePromise = null;
      }
    });
    this.restorePromise = tracked;
    return tracked;
  }
}
