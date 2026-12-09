import { Injectable, inject } from '@angular/core';
import { Observable, catchError, finalize, shareReplay, tap, throwError } from 'rxjs';

import { AuthApi } from '@api/auth.api';
import { NotificationPollingService } from '@core/services/notification-polling.service';
import type { ApiProblem } from '@models/api.model';
import type { TokenResponse } from '@models/auth.model';

import { SessionService } from './session.service';
import { TokenStorage } from './token-storage.service';

@Injectable({ providedIn: 'root' })
export class RefreshCoordinator {
  private readonly api = inject(AuthApi);
  private readonly tokens = inject(TokenStorage);
  private readonly session = inject(SessionService);
  private readonly polling = inject(NotificationPollingService);

  private inFlight: Observable<TokenResponse> | null = null;

  refresh(): Observable<TokenResponse> {
    if (this.inFlight) {
      return this.inFlight;
    }

    const refreshToken = this.tokens.readRefreshToken();
    const request$ = (
      refreshToken
        ? this.api.refresh({ refreshToken })
        : throwError(
            (): ApiProblem => ({
              status: 401,
              code: 'UNAUTHORIZED',
              detail: 'Требуется вход',
              errors: [],
              network: false,
            }),
          )
    ).pipe(
      tap((response) => {
        this.tokens.writeAccessToken(response.accessToken);
        this.tokens.writeRefreshToken(response.refreshToken);
        this.session.applyTokenResponse(response);
      }),
      catchError((error: ApiProblem) => {
        this.clearSession();
        return throwError(() => error);
      }),
      finalize(() => {
        this.inFlight = null;
      }),
      shareReplay({ bufferSize: 1, refCount: true }),
    );

    this.inFlight = request$;
    return request$;
  }

  private clearSession(): void {
    this.session.clear();
    this.tokens.clear();
    this.polling.stop();
  }
}
