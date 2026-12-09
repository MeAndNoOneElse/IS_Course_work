import { TestBed } from '@angular/core/testing';

import { REFRESH_TOKEN_KEY, TokenStorage } from './token-storage.service';

// Covers FR-UI-AUTH-03/04, PLAYBOOK §4.4.1, cross-tab policy §1.4, Module M1.
describe('TokenStorage', () => {
  let storage: TokenStorage;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [TokenStorage] });
    storage = TestBed.inject(TokenStorage);
  });

  it('keeps the access token in memory only', () => {
    storage.writeAccessToken('access-1');

    expect(storage.accessToken()).toBe('access-1');
    expect(localStorage.getItem('accessToken')).toBeNull();

    const persistedValues = Array.from({ length: localStorage.length }, (_, index) => {
      const key = localStorage.key(index);
      return key ? localStorage.getItem(key) : null;
    });

    expect(persistedValues.some((value) => value?.includes('access-1'))).toBe(false);
  });

  it('persists the refresh token under gp.refreshToken', () => {
    storage.writeRefreshToken('refresh-1');

    expect(localStorage.getItem(REFRESH_TOKEN_KEY)).toBe('refresh-1');
    expect(storage.readRefreshToken()).toBe('refresh-1');
  });

  it('clear() removes both tokens', () => {
    storage.writeAccessToken('access-1');
    storage.writeRefreshToken('refresh-1');

    storage.clear();

    expect(storage.accessToken()).toBeNull();
    expect(storage.readRefreshToken()).toBeNull();
    expect(localStorage.getItem(REFRESH_TOKEN_KEY)).toBeNull();
  });

  it('clears the in-memory access token when another tab removes the refresh token', () => {
    storage.writeAccessToken('access-1');
    storage.writeRefreshToken('refresh-1');

    localStorage.removeItem(REFRESH_TOKEN_KEY);
    window.dispatchEvent(
      new StorageEvent('storage', {
        key: REFRESH_TOKEN_KEY,
        newValue: null,
        oldValue: 'refresh-1',
        storageArea: localStorage,
      }),
    );

    expect(storage.accessToken()).toBeNull();
  });

  it('ignores storage events for unrelated keys', () => {
    storage.writeAccessToken('access-1');

    window.dispatchEvent(
      new StorageEvent('storage', {
        key: 'some.other.key',
        newValue: 'value',
        storageArea: localStorage,
      }),
    );

    expect(storage.accessToken()).toBe('access-1');
  });
});
