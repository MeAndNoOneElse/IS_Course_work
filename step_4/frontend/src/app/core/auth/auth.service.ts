import { Injectable, inject } from '@angular/core';
import { Observable, catchError, finalize, map, of, tap } from 'rxjs';

import { AuthApi } from '@api/auth.api';
import { NotificationPollingService } from '@core/services/notification-polling.service';
import type {
  ClientRegisterRequest,
  LoginRequest,
  TokenResponse,
  User,
} from '@models/auth.model';
import type { Role } from '@models/enums';

import { SessionService } from './session.service';
import { TokenStorage } from './token-storage.service';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly api = inject(AuthApi);
  private readonly session = inject(SessionService);
  private readonly tokens = inject(TokenStorage);
  private readonly polling = inject(NotificationPollingService);

  login(request: LoginRequest): Observable<User> {
    return this.api.login(request).pipe(
      tap((response) => this.session.applyTokenResponse(response)),
      map((response) => response.user),
    );
  }

  registerClient(request: ClientRegisterRequest): Observable<User> {
    return this.api.registerClient(request).pipe(
      tap((response) => this.session.applyTokenResponse(response)),
      map((response) => response.user),
    );
  }

  logout(): Observable<void> {
    const refreshToken = this.tokens.readRefreshToken();
    const request$: Observable<unknown> = refreshToken
      ? this.api.logout({ refreshToken })
      : of(undefined);

    return request$.pipe(
      catchError(() => of(undefined)),
      finalize(() => this.clearSession()),
      map(() => undefined),
    );
  }

  refresh(): Observable<TokenResponse> {
    return this.api.refresh({ refreshToken: this.tokens.readRefreshToken() ?? '' });
  }

  me(): Observable<User> {
    return this.api.me();
  }

  restoreSession(): Promise<void> {
    return this.session.restore();
  }

  clearSession(): void {
    this.session.clear();
    this.tokens.clear();
    this.polling.stop();
  }

  homeFor(role: Role | null): string {
    if (role === 'CLIENT') {
      return '/search';
    }
    if (role === 'EMPLOYEE' || role === 'MANAGER') {
      return '/app';
    }
    return '/';
  }
}
