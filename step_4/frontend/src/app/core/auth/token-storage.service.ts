import { Injectable, signal } from '@angular/core';

export const REFRESH_TOKEN_KEY = 'gp.refreshToken';

@Injectable({ providedIn: 'root' })
export class TokenStorage {
  private readonly access = signal<string | null>(null);

  readonly accessToken = this.access.asReadonly();

  constructor() {
    if (typeof window !== 'undefined') {
      window.addEventListener('storage', this.onStorage);
    }
  }

  readRefreshToken(): string | null {
    try {
      return localStorage.getItem(REFRESH_TOKEN_KEY);
    } catch {
      return null;
    }
  }

  writeRefreshToken(token: string): void {
    try {
      localStorage.setItem(REFRESH_TOKEN_KEY, token);
    } catch {
      // Storage can be unavailable (private mode / quota); the session stays in memory.
    }
  }

  writeAccessToken(token: string | null): void {
    this.access.set(token);
  }

  clear(): void {
    this.access.set(null);
    try {
      localStorage.removeItem(REFRESH_TOKEN_KEY);
    } catch {
      // Ignore storage errors: the in-memory token is already cleared.
    }
  }

  private readonly onStorage = (event: StorageEvent): void => {
    if (event.key !== REFRESH_TOKEN_KEY) {
      return;
    }
    if (event.newValue === null) {
      this.access.set(null);
    }
  };
}
