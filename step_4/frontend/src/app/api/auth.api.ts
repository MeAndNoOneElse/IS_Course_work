import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { ApiClient } from '@core/http/api-client';
import type {
  ClientRegisterRequest,
  LoginRequest,
  RefreshRequest,
  TokenResponse,
  User,
} from '@models/auth.model';

@Injectable({ providedIn: 'root' })
export class AuthApi {
  private readonly client = inject(ApiClient);

  login(body: LoginRequest): Observable<TokenResponse> {
    return this.client.post<TokenResponse>('/auth/login', body);
  }

  registerClient(body: ClientRegisterRequest): Observable<TokenResponse> {
    return this.client.post<TokenResponse>('/auth/client/register', body);
  }

  refresh(body: RefreshRequest): Observable<TokenResponse> {
    return this.client.post<TokenResponse>('/auth/refresh', body);
  }

  logout(body: RefreshRequest): Observable<void> {
    return this.client.post<void>('/auth/logout', body);
  }

  me(): Observable<User> {
    return this.client.get<User>('/auth/me');
  }
}
